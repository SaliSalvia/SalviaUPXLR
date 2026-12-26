//
// Optimized Real-ESRGAN tiled inference with adaptive tiles up to 256px,
// persistent session reuse, double-buffered CPU/GPU overlap, and fast pointer loops.
//

#ifndef SUPERIMAGE_UPSCALING_H
#define SUPERIMAGE_UPSCALING_H

#include <cstdint>
#include <jni.h>

#include "Eigen/Core"

#include "jni_common/mnn_model.h"

#define REALESRGAN_INPUT_TILE_SIZE 128
#define REALESRGAN_MAX_TILE_SIZE 256
#define REALESRGAN_INPUT_TILE_PADDING 10

using PixelMatrix = Eigen::Map<Eigen::Matrix<int32_t, Eigen::Dynamic, Eigen::Dynamic, Eigen::RowMajor>>;

class ImageTileInterpreter;

void run_inference_with_interpreter(
        JNIEnv* jni_env,
        jobject progress_tracker,
        jobject coroutine_scope,
        const ImageTileInterpreter& interpreter,
        int scale,
        const PixelMatrix& input_image_matrix,
        PixelMatrix& output_image_matrix,
        int thermal_pause_ms = 0);

void run_inference(
        JNIEnv* jni_env,
        jobject progress_tracker,
        jobject coroutine_scope,
        const mnn_model* model,
        int scale,
        const PixelMatrix& input_image_matrix,
        PixelMatrix& output_image_matrix,
        int requested_tile_size = REALESRGAN_INPUT_TILE_SIZE,
        int backend_mode = 0,
        bool high_power = false,
        int thermal_pause_ms = 0,
        const char* cache_dir = nullptr,
        int model_id = -1);

#endif //SUPERIMAGE_UPSCALING_H
