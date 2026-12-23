//
// Created by Zhenxiang Chen on 08/02/23.
//

#include "coroutine_utils.h"

namespace {

// Looked up once. Kept for the whole process, so a global reference is correct here.
jclass coroutine_scope_class = nullptr;
jmethodID is_active_method = nullptr;

bool resolve_is_active(JNIEnv* env) {
    if (is_active_method != nullptr) {
        return true;
    }

    jclass local_class = env->FindClass("kotlinx/coroutines/CoroutineScopeKt");
    if (local_class == nullptr) {
        env->ExceptionClear();
        return false;
    }

    coroutine_scope_class = static_cast<jclass>(env->NewGlobalRef(local_class));
    env->DeleteLocalRef(local_class);
    if (coroutine_scope_class == nullptr) {
        env->ExceptionClear();
        return false;
    }

    is_active_method = env->GetStaticMethodID(
            coroutine_scope_class,
            "isActive",
            "(Lkotlinx/coroutines/CoroutineScope;)Z");
    if (is_active_method == nullptr) {
        env->ExceptionClear();
        return false;
    }

    return true;
}

}

extern "C" JNIEXPORT bool JNICALL
is_coroutine_scope_active(JNIEnv* env, jobject coroutine_scope) {
    if (!resolve_is_active(env)) {
        // Never cancel the job because the lookup failed
        return true;
    }

    const bool active = env->CallStaticBooleanMethod(
            coroutine_scope_class,
            is_active_method,
            coroutine_scope);

    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return true;
    }

    return active;
}
