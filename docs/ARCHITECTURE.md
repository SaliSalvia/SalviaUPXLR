# Architecture — Salvia-UPSXLR baseline

## 1. Architecture contract

The baseline is an Android image upscaling application based on Kotlin, Jetpack Compose, AndroidX WorkManager, a Kotlin/JNI bridge, C++17, Eigen, and Alibaba MNN. Neural inference uses bundled Real-ESRGAN models. The processing path is on-device; the inspected upstream source configures Vulkan as the primary MNN backend and OpenCL as the backup backend.

This document describes the v1.3.4 architecture as found in the upstream source and the inspected APK. It does not claim that planned items in the roadmap are already implemented.

## 2. Module and responsibility map

| Module / path | Responsibility |
|---|---|
| `app` | Android application, Compose UI, dependency injection, Android lifecycle, WorkManager orchestration |
| `common-models` | Common identifiable model abstractions |
| `shared` | Shared data models such as InputImage, OutputFormat, DataState, DataResult and Changelog |
| `decompose` | Navigation/component lifecycle support |
| `realesrgan:android` | Android-facing model enum, JNI declarations, native library loading and progress bridge |
| `realesrgan:core` | C++ inference pipeline, image tiling, JNI implementation and MNN integration |
| `playstore:base` | Shared tracking/review abstractions |
| `playstore:impl` | Play Store-specific implementation; tracker methods in the inspected source are no-op |
| `playstore:no-op` | Alternate tracker implementation; inspected source contains Matomo dispatch logic |

The app has two product-flavor dimensions, `free` and `playstore`. In the v1.3.4 build script, `freeImplementation` references `:playstore:no-op`, while `playstoreImplementation` references `:playstore:impl`. The module names are historical; inspect the actual source implementation rather than assuming a module called `no-op` never sends telemetry.

## 3. Android application layer

### 3.1 Entry and lifecycle

- `MainActivity` installs the splash screen, enables edge-to-edge content and collects the selected light/dark theme.
- `RootComponent` and `RootNavigation` host navigation between the home and settings components.
- `SuperImageApplication` initializes Koin modules, refreshes the version/changelog state and calls the application tracker.
- `SuperImageWorkManagerInitializer` initializes WorkManager and cancels any stale unique Real-ESRGAN job on initialization.

### 3.2 UI

- UI is written in Kotlin and Jetpack Compose with Material 3.
- `HomePage` selects images through `ActivityResultContracts.GetContent`, shows a preview, provides scale/model and output-format selectors, and displays work progress/result dialogs.
- Landscape and portrait layouts are handled separately.
- `SettingsPage` exposes theme and project/support settings.
- `IntentActivity` and `InputImageIntentManager` support receiving an image through Android's `ACTION_SEND` intent.
- The current model list is X2_PLUS, X4_PLUS and X4_PLUS_ANIME.
- The output format list in the baseline is PNG and JPEG.

### 3.3 State and persistence

- `HomePageComponent.ViewModel` maintains StateFlow/MutableStateFlow for the selected image, output format, model, changelog and worker progress.
- DataStore persists the selected output format and model.
- The selected input is copied from ContentResolver into an app-private temporary file.
- Image dimensions are read using `BitmapFactory.Options.inJustDecodeBounds`.
- Existing temporary image files are managed by `RealESRGANWorkerManager`.

## 4. Processing and worker layer

### 4.1 Work orchestration

`RealESRGANWorkerManager` enqueues one unique `OneTimeWorkRequest` with `ExistingWorkPolicy.KEEP`. It observes WorkManager state, maps worker lifecycle into progress states and exposes a StateFlow to the UI. It also creates and deletes temporary input files, and handles cancellation.

### 4.2 Worker responsibilities

`RealESRGANWorker`:

1. Reads worker input data (input filename, temporary filename, output format and model ID).
2. Decodes the input Bitmap as ARGB_8888.
3. Applies EXIF rotation/flip transformation.
4. Loads the selected MNN model asset into a ByteArray.
5. Allocates a full-size ARGB_8888 output Bitmap.
6. Initializes a foreground worker and progress notification.
7. Invokes the RealESRGAN JNI method.
8. Maps native progress into WorkManager progress and notification updates.
9. Saves the result to `Pictures/SuperImage` through MediaStore on Android Q+ or a FileProvider-backed file on older Android versions.

The worker supports cancellation at tile boundaries through a passed CoroutineScope. A currently executing native inference call is not cooperatively interrupted mid-call.

### 4.3 Model registry

| Model enum | Asset | Scale | Filename suffix |
|---|---|---:|---|
| X2_PLUS | `realesrgan-x2plus.mnn` | ×2 | `_x4` |
| X4_PLUS | `realesrgan-x4plus.mnn` | ×4 | `_x16` |
| X4_PLUS_ANIME | `realesrgan-x4plus-anime.mnn` | ×4 | `_x16_drawing` |

Note: filename suffixes are the exact baseline values; the X2 model's suffix is `_x4`. Do not silently normalize these strings because existing output naming may depend on them.

## 5. Native inference architecture

### 5.1 JNI boundary

- Kotlin `RealESRGAN.runUpscaling(...)` is an external JNI declaration.
- Static initialization loads `MNN_VK`, `MNN_CL` and `realesrgan`.
- `realesrgan_jni.cpp` wraps model bytes and Android Bitmap pixel buffers, calls `run_inference`, catches `ImageTileInterpreterException`, releases model byte-array elements and unlocks Bitmap pixels.
- `JNIProgressTracker` receives progress updates from C++ through JNI method calls.
- `CoroutineScope` is checked from native code to stop processing between tiles after cancellation.

### 5.2 MNN backend

`ImageTileInterpreter` configures Vulkan as primary backend and OpenCL as backup, high memory/power settings, low precision and a thread count based on `std::thread::hardware_concurrency()`. If interpreter creation or backend/session creation fails, native errors are mapped to `CREATE_INTERPRETER` or `CREATE_SESSION`. The inspected baseline does not configure a CPU backend fallback.

### 5.3 Tiling and pixel transform

- Default input tile size: 84.
- Padding: 10 pixels.
- Tiles are processed row-by-row.
- Padding is cropped from the output tile before stitching into the output matrix.
- Input RGB channels are converted to normalized floats.
- Alpha is ignored in the input transform.
- The output conversion writes alpha as 255, so the baseline does not preserve transparency.
- Inference output is stitched into the full output PixelMatrix.

## 6. End-to-end data flow

```text
ACTION_SEND / Image Picker
          |
          v
ContentResolver + DocumentFile
          |
          v
App-private temporary input file
          |
          v
Bitmap bounds / dimensions + EXIF decode
          |
          v
Compose model and output-format selection
          |
          v
RealESRGANWorkerManager
          |
          v
WorkManager unique work request
          |
          v
RealESRGANWorker
   |             |
   |             +--> bundled .mnn model asset
   |
   v
Kotlin RealESRGAN JNI wrapper
          |
          v
C++ JNI bridge
          |
          v
MNN interpreter + Vulkan / OpenCL
          |
          v
84x84 tiled inference with 10px padding
          |
          v
Full output Bitmap
          |
          v
MediaStore (Android Q+) / FileProvider (pre-Q)
          |
          v
Completion notification + Compose result dialog
```

## 7. Persistence, permissions and platform

- Package ID: `com.zhenxiang.superimage`.
- minSdk 24, targetSdk 33, compileSdk 33 at baseline.
- Manifest declares POST_NOTIFICATIONS and WRITE_EXTERNAL_STORAGE capped at API 28.
- A FileProvider serves pre-Q output files.
- DataStore stores selected output format and upscaling model.
- WorkManager notifications report progress and completion.
- Model assets are bundled in the Android library submodule; they are not downloaded on demand by the inspected processing path.

## 8. Architecture invariants

1. Keep app lifecycle and WorkManager orchestration separate from native inference.
2. Keep JNI as a narrow boundary; do not move Android UI/state concerns into C++.
3. Keep model metadata centralized in `UpscalingModel`.
4. Keep tiling, overlap/padding and tensor conversion behavior covered by regression tests before changing them.
5. Preserve EXIF transformation behavior.
6. Preserve output naming unless a migration is documented.
7. Keep original GPL and third-party notices intact.
8. Mark each planned improvement as implemented, validated, or still open; do not conflate these states.
