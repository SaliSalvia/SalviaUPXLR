# Build and repository setup

## 1. Repository layout

The root repository is an orchestration/derivative repository. The complete baseline Android project is mounted as the `upstream/` Git submodule at the v1.3.4 commit. The upstream project declares three nested submodules:

- `realesrgan/core/MNN`
- `realesrgan/core/eigen`
- `realesrgan/android/src/main/assets`

The last path contains the Real-ESRGAN model asset repository. The upstream commit pins all nested gitlinks. Do not copy model files from arbitrary versions or update the submodules independently.

## 2. Bootstrap

From a clean clone:

```bash
git clone --recurse-submodules https://github.com/SaliSalvia/Salvia-UPSXLR.git
cd Salvia-UPSXLR
./scripts/verify-upstream.sh
```

If the repository was cloned without submodules:

```bash
git submodule sync --recursive
git submodule update --init --recursive
./scripts/verify-upstream.sh
```

## 3. Toolchain baseline

The upstream v1.3.4 source records:

| Component | Baseline value |
|---|---|
| Gradle wrapper | 7.5 |
| Kotlin Android plugin | 1.8.0 |
| Jetpack Compose plugin | 1.3.0 |
| compileSdk | 33 |
| targetSdk | 33 |
| minSdk | 24 |
| Java/Kotlin bytecode target | 1.8 |
| Native language | C++17 |
| CMake required by Real-ESRGAN module | 3.22.1 |\n| NDK default selected by AGP 7.3.0 | 23.1.7779620 |

The exact Android Gradle Plugin is declared in `buildSrc/build.gradle.kts` as 7.3.0. The Real-ESRGAN Android module requests CMake 3.22.1. Since no explicit `ndkVersion` is set, AGP 7.3.0 selects its documented default NDK 23.1.7779620. The current Android command-line tools used by CI require JDK 17, and the pinned Gradle 7.5 supports running on JDK 17. Keep these versions pinned for the v1.3.5 baseline.

Recommended host setup for this baseline CI: JDK 17 (Gradle 7.5 supports running on JDK 17), Android SDK platform 33, Build Tools 33.0.2, NDK 23.1.7779620 and CMake 3.22.1, installed through Android SDK Manager.

## 4. Derivative application version\n\nThe pinned source remains the exact upstream `v1.3.4` commit. The tracked overlay sets the derivative application to `versionName 1.3.5` and `versionCode 135`, and includes the required changelog asset. It also contains a narrowly scoped output-stream/file-cleanup fix. Package ID, minimum/target SDK, ABI filters, model registry, UI and JNI/native architecture remain unchanged.\n\n## 5. Apply the tracked patch series

```bash
./scripts/apply-patches.sh
```

Patches are applied only inside the local `upstream/` submodule worktree. The pinned upstream commit remains the immutable reference; the derivative patch set stays in the root repository.

## 6. Build the free release variant

```bash
./scripts/build-free-release.sh
```

Equivalent direct command after bootstrap and patch application:

```bash
cd upstream
./gradlew :app:assembleFreeRelease
```

Expected APK path:

```
upstream/app/build/outputs/apk/free/release/app-free-release.apk
```

The build script locates and prints the actual APK produced by Gradle instead of assuming a fixed filename. GitHub Actions builds and uploads the unsigned release APK only after unit tests and release compilation pass.

## 7. Build and validation sequence

1. Verify the pinned upstream commit and nested submodules.
2. Build the unmodified upstream baseline first when investigating regressions.
3. Apply the derivative patch series.
4. Run unit tests and assemble debug/release variants.
5. Install on a physical device and test image selection, model selection, progress, cancellation, retry and output opening.
6. Validate PNG and JPEG output by reopening files and checking dimensions/metadata.
7. Run large-image and low-memory tests; capture crash logs and peak memory.
8. Record device model, Android API level, ABI, GPU and backend for each validation result.

## 8. Release signing\n\nThe current CI artifact is intentionally unsigned. Do not place a keystore or signing passwords in this repository. A production APK needs a release key provided through a protected local environment or GitHub Actions secrets. Since the application ID is preserved as `com.zhenxiang.superimage`, installing the new APK as an in-place update also requires a signing certificate compatible with the installed application; a different key requires uninstalling the old app before installing the derivative build. The certificate observed in the supplied APK is not a substitute for possession of its signing private key.\n\n## 9. Important

- Do not commit generated `build/`, local.properties, signing keys, APKs or model binaries into normal Git history.
- Do not update Gradle, Kotlin, AGP, NDK, MNN, Eigen or model assets as part of an unrelated fix.
- Do not publish a release until all P0 release blockers and required P1 tests pass.
