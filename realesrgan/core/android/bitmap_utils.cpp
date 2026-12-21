//
// Created by Zhenxiang Chen on 18/02/23.
//

#include <android/bitmap.h>

#include "bitmap_utils.h"

extern "C" JNIEXPORT image_dimensions JNICALL
get_bitmap_dimensions(JNIEnv* env, jobject bitmap) {
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return {.width = 0, .height = 0};
    }

    // The native code reads and writes packed RGBA pixels
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        return {.width = 0, .height = 0};
    }

    return {
        .width = static_cast<int>(info.width),
        .height = static_cast<int>(info.height)
    };
}
