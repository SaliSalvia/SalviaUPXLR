#include <android/bitmap.h>
#include <jni.h>

#include <algorithm>
#include <chrono>
#include <memory>
#include <mutex>
#include <new>
#include <string>

#include "bitmap_utils.h"
#include "../image_tile_interpreter.h"
#include "../jni_common/mnn_model.h"
#include "../upscaling.h"

namespace {

constexpr int ERROR_UNKNOWN = -1;
constexpr int ERROR_BITMAP_LOCK = 3;
constexpr int ERROR_OUT_OF_MEMORY = 4;
constexpr int ERROR_INPUT_IMAGE = 5;

std::mutex g_interpreter_mutex;
std::unique_ptr<ImageTileInterpreter> g_cached_interpreter;

std::string jstring_to_std(JNIEnv* env, jstring value) {
    if (value == nullptr) {
        return {};
    }
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) {
        return {};
    }
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

jint execute_upscaling(
        JNIEnv *env,
        jobject progress_tracker,
        jobject coroutine_scope,
        jbyteArray model_data_jarray,
        jint model_id,
        jint scale,
        jobject input_bitmap,
        jobject output_bitmap,
        jint tile_size,
        jint backend_mode,
        jboolean high_power,
        jint thermal_pause_ms,
        jstring cache_dir_jstring) {

    if (env->GetArrayLength(model_data_jarray) <= 0) {
        return ERROR_INPUT_IMAGE;
    }

    const mnn_model model = mnn_model_from_jbytes(env, model_data_jarray);
    if (model.data == nullptr) {
        return ERROR_OUT_OF_MEMORY;
    }

    void* input_bitmap_buffer = nullptr;
    if (AndroidBitmap_lockPixels(env, input_bitmap, &input_bitmap_buffer) != ANDROID_BITMAP_RESULT_SUCCESS
        || input_bitmap_buffer == nullptr) {
        env->ReleaseByteArrayElements(model_data_jarray, model.data, JNI_ABORT);
        return ERROR_BITMAP_LOCK;
    }

    void* output_bitmap_buffer = nullptr;
    if (AndroidBitmap_lockPixels(env, output_bitmap, &output_bitmap_buffer) != ANDROID_BITMAP_RESULT_SUCCESS
        || output_bitmap_buffer == nullptr) {
        AndroidBitmap_unlockPixels(env, input_bitmap);
        env->ReleaseByteArrayElements(model_data_jarray, model.data, JNI_ABORT);
        return ERROR_BITMAP_LOCK;
    }

    const image_dimensions input_dimens = get_bitmap_dimensions(env, input_bitmap);
    const image_dimensions output_dimens = get_bitmap_dimensions(env, output_bitmap);
    const std::string cache_dir = jstring_to_std(env, cache_dir_jstring);

    int result = 0;

    if (input_dimens.width <= 0 || input_dimens.height <= 0
        || output_dimens.width != input_dimens.width * scale
        || output_dimens.height != input_dimens.height * scale) {
        result = ERROR_INPUT_IMAGE;
    } else {
        const PixelMatrix input_image_matrix(
                (int*) input_bitmap_buffer,
                input_dimens.height,
                input_dimens.width);

        PixelMatrix output_image_matrix(
                (int*) output_bitmap_buffer,
                output_dimens.height,
                output_dimens.width);

        const int safe_tile = std::clamp<int>(tile_size, 64, REALESRGAN_MAX_TILE_SIZE);
        const int target_w = std::min<int>(safe_tile, input_dimens.width);
        const int target_h = std::min<int>(safe_tile, input_dimens.height);
        const bool prefer_high_power = (high_power == JNI_TRUE);

        try {
            std::lock_guard<std::mutex> lock(g_interpreter_mutex);
            if (!g_cached_interpreter || !g_cached_interpreter->matches(
                    model_id, target_w, target_h, backend_mode, prefer_high_power)) {
                g_cached_interpreter.reset();
                g_cached_interpreter = std::make_unique<ImageTileInterpreter>(
                        &model,
                        image_dimensions{.width = target_w, .height = target_h},
                        backend_mode,
                        prefer_high_power,
                        cache_dir.empty() ? nullptr : cache_dir.c_str(),
                        model_id);
            }

            run_inference_with_interpreter(
                    env,
                    progress_tracker,
                    coroutine_scope,
                    *g_cached_interpreter,
                    scale,
                    input_image_matrix,
                    output_image_matrix,
                    thermal_pause_ms);
        } catch (ImageTileInterpreterException& e) {
            g_cached_interpreter.reset();
            result = e.error;
        } catch (std::bad_alloc&) {
            g_cached_interpreter.reset();
            result = ERROR_OUT_OF_MEMORY;
        } catch (...) {
            g_cached_interpreter.reset();
            result = ERROR_UNKNOWN;
        }
    }

    env->ReleaseByteArrayElements(model_data_jarray, model.data, JNI_ABORT);
    AndroidBitmap_unlockPixels(env, input_bitmap);
    AndroidBitmap_unlockPixels(env, output_bitmap);

    return result;
}

}

extern "C" JNIEXPORT jint JNICALL
Java_com_zhenxiang_realesrgan_RealESRGAN_runUpscaling(
        JNIEnv *env,
        jobject /* thiz */,
        jobject progress_tracker,
        jobject coroutine_scope,
        jbyteArray model_data_jarray,
        jint scale,
        jobject input_bitmap,
        jobject output_bitmap) {
    return execute_upscaling(
            env,
            progress_tracker,
            coroutine_scope,
            model_data_jarray,
            -1,
            scale,
            input_bitmap,
            output_bitmap,
            REALESRGAN_INPUT_TILE_SIZE,
            BACKEND_AUTO,
            JNI_FALSE,
            0,
            nullptr);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_zhenxiang_realesrgan_RealESRGAN_runUpscalingNativeOptimized(
        JNIEnv *env,
        jobject /* thiz */,
        jobject progress_tracker,
        jobject coroutine_scope,
        jbyteArray model_data_jarray,
        jint model_id,
        jint scale,
        jobject input_bitmap,
        jobject output_bitmap,
        jint tile_size,
        jint backend_mode,
        jboolean high_power,
        jint thermal_pause_ms,
        jstring cache_dir) {
    return execute_upscaling(
            env,
            progress_tracker,
            coroutine_scope,
            model_data_jarray,
            model_id,
            scale,
            input_bitmap,
            output_bitmap,
            tile_size,
            backend_mode,
            high_power,
            thermal_pause_ms,
            cache_dir);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_zhenxiang_realesrgan_RealESRGAN_benchmarkBackendNative(
        JNIEnv *env,
        jobject /* thiz */,
        jbyteArray model_data_jarray,
        jint model_id,
        jint backend_mode,
        jstring cache_dir_jstring) {
    if (env->GetArrayLength(model_data_jarray) <= 0) {
        return -1;
    }
    const mnn_model model = mnn_model_from_jbytes(env, model_data_jarray);
    if (model.data == nullptr) {
        return -1;
    }
    const std::string cache_dir = jstring_to_std(env, cache_dir_jstring);
    jlong elapsed_ms = -1;
    try {
        ImageTileInterpreter interpreter(
                &model,
                image_dimensions{.width = 64, .height = 64},
                backend_mode,
                true,
                cache_dir.empty() ? nullptr : cache_dir.c_str(),
                model_id);
        const std::string active(interpreter.active_backend);
        if ((backend_mode == BACKEND_VULKAN && active != "Vulkan")
            || (backend_mode == BACKEND_OPENCL && active != "OpenCL")) {
            elapsed_ms = -1;
        } else {
            // Warm-up run so shader compilation is excluded from measured throughput.
            interpreter.inference();
            const auto start = std::chrono::steady_clock::now();
            interpreter.inference();
            elapsed_ms = static_cast<jlong>(std::chrono::duration_cast<std::chrono::milliseconds>(
                    std::chrono::steady_clock::now() - start).count());
        }
    } catch (...) {
        elapsed_ms = -1;
    }
    env->ReleaseByteArrayElements(model_data_jarray, model.data, JNI_ABORT);
    return elapsed_ms;
}

extern "C" JNIEXPORT void JNICALL
Java_com_zhenxiang_realesrgan_RealESRGAN_releaseSessionCacheNative(
        JNIEnv * /* env */,
        jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_interpreter_mutex);
    g_cached_interpreter.reset();
}
