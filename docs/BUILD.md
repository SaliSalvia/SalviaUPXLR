# Build & GitHub Actions Guide

## Requirements

- JDK 21 (Temurin recommended)
- Gradle 9.3.1 (via `./gradlew`), AGP 9.1.1, Kotlin 2.2.10
- Android SDK: `platforms;android-36`, `build-tools;36.0.0`, `platforms;android-33`
- Native toolchain (for full Real-ESRGAN APK builds): `ndk;23.1.7779620` and `cmake;3.22.1`
- Git submodules defined in `.gitmodules`:
  - `realesrgan/core/MNN`
  - `realesrgan/core/eigen`
  - `realesrgan/android/src/main/assets` (contains `realesrgan-x2plus.mnn`, `realesrgan-x4plus.mnn`, `realesrgan-x4plus-anime.mnn`)

## Dual-Mode Build

`:realesrgan:android` automatically detects whether the `MNN` and `eigen`
submodules are present:

- **Full native build** (GitHub Actions / local clone with submodules): enables
  CMake `3.22.1`, NDK `23.1.7779620`, `arm64-v8a` and `armeabi-v7a` ABIs,
  Vulkan + OpenCL backends, and builds `librealesrgan.so`, `libMNN.so`,
  `libMNN_VK.so`, and `libMNN_CL.so`. At runtime, `RealESRGAN` loads
  `librealesrgan.so` via JNI.
- **Preview build** (without submodules or `.mnn` assets): skips native CMake
  compilation and runs the pure-Kotlin tiled fallback with the exact same UI,
  queue, history, compare, and settings contract.

## Clone with Submodules

```bash
git clone --recurse-submodules https://github.com/SaliSalvia/SalviaUPXLR.git
```

For an existing clone:

```bash
git submodule update --init --recursive
```

## Debug Keystore

The repository tracks `debug.keystore.base64` (never raw `*.keystore` files).
To recreate `debug.keystore` locally:

```bash
base64 -d debug.keystore.base64 > debug.keystore
```

GitHub Actions restores `debug.keystore` automatically before running
`:app:assembleDebug`.

## Local Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug :app:assembleRelease
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (`com.zhenxiang.superimage.debug`)
- Release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` (`com.zhenxiang.superimage`, unsigned—sign with your own release keystore before distribution)

## Verify APKs

```bash
bash scripts/verify-apk.sh app/build/outputs/apk/debug/app-debug.apk debug
bash scripts/verify-apk.sh app/build/outputs/apk/release/app-release-unsigned.apk release
```

`scripts/verify-apk.sh` checks package IDs, `versionCode=200`,
`versionName=2.0.0*`, `arm64-v8a` and `armeabi-v7a` ABIs, all four native
libraries per ABI, all three `.mnn` models, and `assets/changelog.txt`. It
prefers `BUILD_TOOLS_VERSION` (`36.0.0` by default) and falls back to the newest
installed `build-tools/*` directory.

## GitHub Actions

`.github/workflows/android-build.yml` runs on every branch push, pull request,
and manual `workflow_dispatch`. It:

1. Checks out the repository with `submodules: recursive`.
2. Verifies `MNN`, `eigen`, and all three `.mnn` model files exist.
3. Restores `debug.keystore` from `debug.keystore.base64`.
4. Installs JDK 21 and Android SDK/NDK/CMake packages.
5. Runs `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleRelease`.
6. Verifies both APKs with `scripts/verify-apk.sh`.
7. Writes APK sizes and SHA-256 hashes to the workflow summary.
8. Uploads `salviaupxlr-debug-apk` and `salviaupxlr-release-unsigned-apk` for 30 days.
