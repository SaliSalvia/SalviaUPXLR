# Keep JNI callbacks and native bridge methods intact when R8 minification runs.
-keepclassmembers class com.zhenxiang.realesrgan.RealESRGAN {
    native <methods>;
}
-keepclassmembers class com.zhenxiang.realesrgan.JNIProgressTracker {
    void setProgress(float, long);
}
-keep class kotlinx.coroutines.CoroutineScopeKt {
    boolean isActive(kotlinx.coroutines.CoroutineScope);
}
