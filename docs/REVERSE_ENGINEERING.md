# APK reverse-engineering and provenance report

**Inspection date:** 2026-12-08  
**Input artifact:** `base.apk`  
**Status:** Static inspection and upstream source comparison completed at an initial level. No APK modifications or rebuilt APK have been produced.

## 1. Artifact identity

| Field | Observed value |
|---|---|
| Input filename | `base.apk` |
| Size | 151,630,131 bytes (about 145 MiB) |
| SHA-256 | `ecb1153531b71f3d8f4dd30fcc628a79695ce05f20c17926b308ee1772e9c189` |
| Package ID | `com.zhenxiang.superimage` |
| Version name / code | `1.3.4 / 134` |
| minSdk / targetSdk | `24 / 33` |
| compileSdk in matching source | `33` |
| ABIs observed | `arm64-v8a`, `armeabi-v7a` |
| DEX | One `classes.dex`, DEX 037 |

The file is a valid ZIP/APK archive. Manifest, DEX, resources, model assets and native libraries were included in the initial inventory.

## 2. Upstream match

- Repository: [Lucchetto/SuperImage](https://github.com/Lucchetto/SuperImage)
- Tag: `v1.3.4`
- Commit: `a278817552474c47f94abb1c10685209744f95a4`
- Release publication date: 2023-04-13
- License: GNU GPL v3.0

The package/version/build configuration matches the v1.3.4 source. The upstream official APK asset `app-free-release.apk` is 152,014,046 bytes, 383,915 bytes larger than the supplied APK. Byte-for-byte identity is therefore not established. The safe conclusion is that this APK is from the same project/version lineage or a closely related build; exact binary provenance needs certificate, hash, DEX and native-library comparison.

## 3. Architecture identified

- Kotlin + Jetpack Compose Android UI.
- AndroidX WorkManager for background image processing.
- Three bundled Real-ESRGAN MNN models: ×2, ×4 and ×4 Anime.
- Native C++17 inference layer with JNI.
- MNN, Eigen and Real-ESRGAN model-asset submodules.
- Vulkan primary and OpenCL backup backend.
- Input tiling at 84×84 with 10-pixel padding.
- PNG and JPEG output.
- Progress notifications, cancel/retry flow and EXIF transformation.
- ABI directories include ARM64 and ARMv7.

## 4. Main source paths

| Responsibility | Path in upstream |
|---|---|
| Activity entry | `app/src/main/java/com/zhenxiang/superimage/MainActivity.kt` |
| Main UI | `app/src/main/java/com/zhenxiang/superimage/home/HomePage.kt` |
| ViewModel / image input | `app/src/main/java/com/zhenxiang/superimage/home/HomePageComponent.kt` |
| Worker | `app/src/main/java/com/zhenxiang/superimage/work/RealESRGANWorker.kt` |
| Work manager | `app/src/main/java/com/zhenxiang/superimage/work/RealESRGANWorkerManager.kt` |
| JNI declaration | `realesrgan/android/src/main/java/com/zhenxiang/realesrgan/RealESRGAN.kt` |
| Model registry | `realesrgan/android/src/main/java/com/zhenxiang/realesrgan/UpscalingModel.kt` |
| JNI bridge | `realesrgan/core/android/realesrgan_jni.cpp` |
| Tile interpreter | `realesrgan/core/image_tile_interpreter.cpp` |
| Upscaling pipeline | `realesrgan/core/upscaling.cpp` |

## 5. Findings

### P0 — Output and native resource correctness

1. The Android Q+ `saveOutputImage()` path opens a ContentResolver output stream without `use{}`; explicit close/flush is not guaranteed by the function.
2. Bitmap release behavior differs between Q+ and pre-Q paths and is not unified across exception/failure paths.
3. The native bridge does not check the return status of `AndroidBitmap_lockPixels` before using the pixel buffers.

### P1 — Memory and image compatibility

1. Input is decoded as a full ARGB_8888 Bitmap.
2. Full-size output Bitmap is allocated as `width × scale` by `height × scale`; tiled inference does not make the entire image memory-bounded.
3. A full model asset is read into a ByteArray through `readBytes()`.
4. Alpha is ignored when converting input pixels and output pixels are written with alpha 255.
5. Vulkan/OpenCL are configured; CPU fallback is not configured in the inspected code.
6. Cancellation is polled between tiles, not in the middle of one MNN inference call.
7. EXIF transformations exist and need a regression fixture suite.

### P2 — Incomplete product scope

- Batch processing is not implemented in the inspected baseline.
- Transparent-image support is not implemented.
- Before/after compare and output-management workflow require product completion.
- Backend and memory-aware controls require design and implementation.
- Device/GPU/ABI test coverage must be established.

## 6. Telemetry observation

The inspected source contains Matomo SDK code and endpoint `https://superimage.matomo.cloud/matomo.php`. The repository defines two product flavors and different tracker implementations. The exact resolved variant must be inspected; do not infer telemetry behavior from the module names alone.

## 7. Current validation boundary

- APK identity, package metadata and basic structure were inspected.
- Upstream source tag v1.3.4 and relevant Kotlin/C++ files were inspected.
- No clean Android build was run here.
- No instrumented/device tests were run here.
- No new APK was produced.
- The supplied APK is not asserted to be byte-identical to the official upstream release.

See [ROADMAP.md](ROADMAP.md) for fix priorities and acceptance criteria.
