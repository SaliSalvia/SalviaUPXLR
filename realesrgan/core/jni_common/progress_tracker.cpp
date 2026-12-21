//
// Created by Zhenxiang Chen on 22/12/22.
//

#include "progress_tracker.h"

extern "C" JNIEXPORT void JNICALL
set_progress_percentage(JNIEnv* env, jobject progress_tracker, float percentage, int64_t estimated_time) {
    jclass clazz = env->GetObjectClass(progress_tracker);
    if (clazz == nullptr) {
        env->ExceptionClear();
        return;
    }

    jmethodID method = env->GetMethodID(clazz, "setProgress", "(FJ)V");
    if (method == nullptr) {
        env->ExceptionClear();
        env->DeleteLocalRef(clazz);
        return;
    }

    env->CallVoidMethod(progress_tracker, method, percentage, estimated_time);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    // Without this the local reference table fills up on large images
    env->DeleteLocalRef(clazz);
}
