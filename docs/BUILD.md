# Build

## Requirements

- JDK 17
- Android SDK with platform 33, build-tools 33.0.2, NDK 23.1.7779620 and CMake 3.22.1
- Git submodules: MNN, Eigen and the Real-ESRGAN model files

## Clone

```bash
git clone --recurse-submodules https://github.com/SaliSalvia/Salvia-UPSXLR.git
```

For an existing clone:

```bash
git submodule update --init --recursive
```

## Local build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The debug APK is signed with the debug key and installs next to the release
build (package `com.zhenxiang.superimage.debug`). The release APK is unsigned;
sign it with your own key before you install or publish it.

## Check an APK

```bash
bash scripts/verify-apk.sh app/build/outputs/apk/debug/app-debug.apk debug
bash scripts/verify-apk.sh app/build/outputs/apk/release/app-release-unsigned.apk release
```

The script checks the package id, version 2.0.0 (200), both ABIs, the native
libraries, the three models and the changelog asset.

## GitHub Actions

`.github/workflows/android-build.yml` runs on pushes to `main`, pull requests
and manual dispatch. It checks out the submodules, installs JDK 17 and the SDK
packages, runs the unit tests, builds the debug and release APKs, verifies both
and uploads them as `salvia-debug-apk` and `salvia-release-unsigned-apk`.
