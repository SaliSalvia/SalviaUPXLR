//
// Optimized tiled inference:
// - Raw contiguous pointer packing/unpacking (eliminating Eigen per-pixel indexing overhead)
// - Double-buffered CPU/GPU overlap (packs tile N+1 and writes tile N-1 while GPU runs tile N)
// - Adaptive tile size up to 256px to cut redundant 10px overlap computation
// - Single-pass fast path when entire image fits within the tile budget
// - Strictly lossless (keeps full 10px overlap padding for seamless tile joins)
//

#include "upscaling.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstring>
#include <thread>
#include <utility>
#include <vector>

#include "jni_common/coroutine_utils.h"
#include "jni_common/progress_tracker.h"
#include "image_tile_interpreter.h"

namespace {

constexpr float INV_255 = 1.0f / 255.0f;

struct TileJob {
    int x = 0;
    int y = 0;
    int pad_x_left = 0;
    int pad_x_right = 0;
    int pad_y_top = 0;
    int pad_y_bottom = 0;
    int crop_w = 0;
    int crop_h = 0;
};

inline std::pair<int, int> calculate_axis_padding(
        const int position,
        const int axis_size,
        const int tile_size,
        const int padding) {
    if (axis_size <= tile_size) {
        return {0, 0};
    } else if (position == 0) {
        return {0, padding};
    } else if (axis_size - position <= tile_size - padding) {
        return {tile_size - (axis_size - position), 0};
    } else {
        return {padding, padding};
    }
}

void build_tile_schedule(
        const int width,
        const int height,
        const int tile_w,
        const int tile_h,
        const int padding,
        std::vector<TileJob>& jobs) {
    jobs.clear();
    if (width <= tile_w && height <= tile_h) {
        // Whole-image single-pass fast path (zero overlap waste).
        jobs.push_back(TileJob{0, 0, 0, 0, 0, 0, width, height});
        return;
    }

    int y = 0;
    while (y < height) {
        const auto [pad_top, pad_bottom] = calculate_axis_padding(y, height, tile_h, padding);
        const int valid_h = tile_h - pad_top - pad_bottom;

        int x = 0;
        while (x < width) {
            const auto [pad_left, pad_right] = calculate_axis_padding(x, width, tile_w, padding);
            const int valid_w = tile_w - pad_left - pad_right;
            jobs.push_back(TileJob{x, y, pad_left, pad_right, pad_top, pad_bottom, valid_w, valid_h});
            x += valid_w;
        }
        y += valid_h;
    }
}

/**
 * Packs ARGB pixels directly into the exact transposed (C, W, H) float tensor layout
 * expected by the existing MNN session without Eigen block overhead.
 */
void pack_tile_to_float(
        const int32_t* input_pixels,
        const int input_stride,
        const int src_x,
        const int src_y,
        const int tile_w,
        const int tile_h,
        float* dst_tensor) {
    const int plane_size = tile_w * tile_h;
    float* ch_b = dst_tensor;
    float* ch_g = dst_tensor + plane_size;
    float* ch_r = dst_tensor + plane_size * 2;

    for (int row = 0; row < tile_h; ++row) {
        const int32_t* src_row = input_pixels + (src_y + row) * input_stride + src_x;
        for (int col = 0; col < tile_w; ++col) {
            const int32_t pixel = src_row[col];
            const int out_idx = col * tile_h + row;
            ch_b[out_idx] = static_cast<float>(pixel & 0xff) * INV_255;
            ch_g[out_idx] = static_cast<float>((pixel >> 8) & 0xff) * INV_255;
            ch_r[out_idx] = static_cast<float>((pixel >> 16) & 0xff) * INV_255;
        }
    }
}

/**
 * Unpacks cropped region from (C, W_out, H_out) float tensor directly into ARGB output memory.
 */
void unpack_cropped_tile(
        const float* src_tensor,
        const int out_tile_w,
        const int out_tile_h,
        const int crop_x_offset,
        const int crop_y_offset,
        const int crop_w,
        const int crop_h,
        int32_t* output_pixels,
        const int output_stride,
        const int dst_x,
        const int dst_y) {
    const int plane_size = out_tile_w * out_tile_h;
    const float* ch_b = src_tensor;
    const float* ch_g = src_tensor + plane_size;
    const float* ch_r = src_tensor + plane_size * 2;

    for (int row = 0; row < crop_h; ++row) {
        const int ty = row + crop_y_offset;
        int32_t* dst_row = output_pixels + (dst_y + row) * output_stride + dst_x;
        for (int col = 0; col < crop_w; ++col) {
            const int src_idx = (col + crop_x_offset) * out_tile_h + ty;
            const uint8_t r = static_cast<uint8_t>(std::clamp<float>(ch_r[src_idx] * 255.0f, 0.0f, 255.0f));
            const uint8_t g = static_cast<uint8_t>(std::clamp<float>(ch_g[src_idx] * 255.0f, 0.0f, 255.0f));
            const uint8_t b = static_cast<uint8_t>(std::clamp<float>(ch_b[src_idx] * 255.0f, 0.0f, 255.0f));
            dst_row[col] = static_cast<int32_t>((255u << 24) | (static_cast<uint32_t>(r) << 16) | (static_cast<uint32_t>(g) << 8) | b);
        }
    }
}

}

void run_inference_with_interpreter(
        JNIEnv* jni_env,
        jobject progress_tracker,
        jobject coroutine_scope,
        const ImageTileInterpreter& interpreter,
        const int scale,
        const PixelMatrix& input_image_matrix,
        PixelMatrix& output_image_matrix,
        const int thermal_pause_ms) {

    const auto start = std::chrono::high_resolution_clock::now();

    const int width = static_cast<int>(input_image_matrix.cols());
    const int height = static_cast<int>(input_image_matrix.rows());
    const int output_stride = static_cast<int>(output_image_matrix.cols());
    const int tile_w = interpreter.tile_dimensions.width;
    const int tile_h = interpreter.tile_dimensions.height;
    const int out_tile_w = tile_w * scale;
    const int out_tile_h = tile_h * scale;

    const int32_t* input_pixels = input_image_matrix.data();
    int32_t* output_pixels = output_image_matrix.data();

    std::vector<TileJob> jobs;
    build_tile_schedule(width, height, tile_w, tile_h, REALESRGAN_INPUT_TILE_PADDING, jobs);
    if (jobs.empty()) {
        set_progress_percentage(jni_env, progress_tracker, 100.0f, 0);
        return;
    }

    set_progress_percentage(jni_env, progress_tracker, 0.0f);

    // Single-pass zero-copy fast path: skip staging allocations and memcpy completely.
    if (jobs.size() == 1) {
        if (!is_coroutine_scope_active(jni_env, coroutine_scope)) {
            return;
        }
        const TileJob& only = jobs[0];
        pack_tile_to_float(
                input_pixels,
                width,
                only.x - only.pad_x_left,
                only.y - only.pad_y_top,
                tile_w,
                tile_h,
                interpreter.input_buffer);
        interpreter.inference();
        unpack_cropped_tile(
                interpreter.output_buffer,
                out_tile_w,
                out_tile_h,
                only.pad_x_left * scale,
                only.pad_y_top * scale,
                only.crop_w * scale,
                only.crop_h * scale,
                output_pixels,
                output_stride,
                only.x * scale,
                only.y * scale);
        set_progress_percentage(jni_env, progress_tracker, 100.0f, 0);
        return;
    }

    const size_t input_floats = static_cast<size_t>(REALESRGAN_IMAGE_CHANNELS) * tile_w * tile_h;
    const size_t output_floats = static_cast<size_t>(REALESRGAN_IMAGE_CHANNELS) * out_tile_w * out_tile_h;
    const size_t input_bytes = input_floats * sizeof(float);
    const size_t output_bytes = output_floats * sizeof(float);

    std::vector<float> next_input_staging(input_floats);
    std::vector<float> prev_output_staging(output_floats);

    int64_t processed_pixels = 0;
    const double total_output_pixels = static_cast<double>(output_image_matrix.size());

    // Pre-pack the first tile directly into the interpreter input buffer.
    pack_tile_to_float(
            input_pixels,
            width,
            jobs[0].x - jobs[0].pad_x_left,
            jobs[0].y - jobs[0].pad_y_top,
            tile_w,
            tile_h,
            interpreter.input_buffer);

    bool has_prev_output = false;
    TileJob prev_job{};

    const size_t total_jobs = jobs.size();
    for (size_t i = 0; i < total_jobs; ++i) {
        if (!is_coroutine_scope_active(jni_env, coroutine_scope)) {
            return;
        }

        const TileJob& current = jobs[i];
        const bool has_next = (i + 1) < total_jobs;

        // Overlap CPU unpack(tile i-1) + CPU pack(tile i+1) with GPU inference(tile i).
        std::thread cpu_worker;
        if (has_prev_output || has_next) {
            const TileJob next_job = has_next ? jobs[i + 1] : TileJob{};
            cpu_worker = std::thread([&]() {
                if (has_prev_output) {
                    unpack_cropped_tile(
                            prev_output_staging.data(),
                            out_tile_w,
                            out_tile_h,
                            prev_job.pad_x_left * scale,
                            prev_job.pad_y_top * scale,
                            prev_job.crop_w * scale,
                            prev_job.crop_h * scale,
                            output_pixels,
                            output_stride,
                            prev_job.x * scale,
                            prev_job.y * scale);
                }
                if (has_next) {
                    pack_tile_to_float(
                            input_pixels,
                            width,
                            next_job.x - next_job.pad_x_left,
                            next_job.y - next_job.pad_y_top,
                            tile_w,
                            tile_h,
                            next_input_staging.data());
                }
            });
        }

        interpreter.inference();

        if (cpu_worker.joinable()) {
            cpu_worker.join();
        }

        // Preserve current tile output for overlapped write during next iteration.
        std::memcpy(prev_output_staging.data(), interpreter.output_buffer, output_bytes);
        prev_job = current;
        has_prev_output = true;

        if (has_next) {
            std::memcpy(interpreter.input_buffer, next_input_staging.data(), input_bytes);
        }

        if (thermal_pause_ms > 0) {
            std::this_thread::sleep_for(std::chrono::milliseconds(thermal_pause_ms));
        }

        processed_pixels += static_cast<int64_t>(current.crop_w * scale) * static_cast<int64_t>(current.crop_h * scale);
        const float progress = static_cast<float>(100.0 * (static_cast<double>(processed_pixels) / total_output_pixels));
        int64_t estimated_millis_left = -1;
        if (progress > 0.0f) {
            const double percentage_execution_millis = std::chrono::duration<double, std::milli>(
                    std::chrono::high_resolution_clock::now() - start).count() / progress;
            estimated_millis_left = static_cast<int64_t>(std::round((100.0 - progress) * percentage_execution_millis));
        }
        set_progress_percentage(jni_env, progress_tracker, progress, estimated_millis_left);
    }

    // Flush the final tile output.
    if (has_prev_output) {
        unpack_cropped_tile(
                prev_output_staging.data(),
                out_tile_w,
                out_tile_h,
                prev_job.pad_x_left * scale,
                prev_job.pad_y_top * scale,
                prev_job.crop_w * scale,
                prev_job.crop_h * scale,
                output_pixels,
                output_stride,
                prev_job.x * scale,
                prev_job.y * scale);
    }
}

void run_inference(
        JNIEnv* jni_env,
        jobject progress_tracker,
        jobject coroutine_scope,
        const mnn_model* model,
        const int scale,
        const PixelMatrix& input_image_matrix,
        PixelMatrix& output_image_matrix,
        const int requested_tile_size,
        const int backend_mode,
        const bool high_power,
        const int thermal_pause_ms,
        const char* cache_dir,
        const int model_id) {

    const int safe_tile = std::clamp(requested_tile_size, 64, REALESRGAN_MAX_TILE_SIZE);
    const ImageTileInterpreter interpreter(
            model,
            {
                .width = std::min<int>(safe_tile, static_cast<int>(input_image_matrix.cols())),
                .height = std::min<int>(safe_tile, static_cast<int>(input_image_matrix.rows()))
            },
            backend_mode,
            high_power,
            cache_dir,
            model_id);

    run_inference_with_interpreter(
            jni_env,
            progress_tracker,
            coroutine_scope,
            interpreter,
            scale,
            input_image_matrix,
            output_image_matrix,
            thermal_pause_ms);
}
