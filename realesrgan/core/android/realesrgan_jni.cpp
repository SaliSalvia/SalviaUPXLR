#include <android/bitmap.h>
#include <jni.h>

#include <new>

#include "bitmap_utils.h"
#include "../image_tile_interpreter.h"
#include "../jni_common/mnn_model.h"
#include "../upscaling.h"

namespace {

// Mirrors InterpreterErrorCodes in the app module
constexpr int ERROR_UNKNOWN = 0;
constexpr int ERROR_BITMAP_LOCK = 3;
constexpr int ERROR_OUT_OF_MEMORY = 4;
constexpr int ERROR_INPUT_IMAGE = 5;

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

        try {
            run_inference(
                    env,
                    progress_tracker,
                    coroutine_scope,
                    &model,
                    scale,
                    input_image_matrix,
                    output_image_matrix);
        } catch (ImageTileInterpreterException& e) {
            result = e.error;
        } catch (std::bad_alloc&) {
            result = ERROR_OUT_OF_MEMORY;
        } catch (...) {
            result = ERROR_UNKNOWN;
        }
    }

    // Cleanup and return data. The model bytes are read-only, so skip the copy back.
    env->ReleaseByteArrayElements(model_data_jarray, model.data, JNI_ABORT);
    AndroidBitmap_unlockPixels(env, input_bitmap);
    AndroidBitmap_unlockPixels(env, output_bitmap);

    return result;
}
