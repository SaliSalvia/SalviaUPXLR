# Architecture

## Layers

```
MainActivity ──> SalviaApp (Compose) ──> HomeScreen / SettingsScreen
                     │
                     └──> HomeViewModel ──> AppGraph
                                              ├── SettingsRepository (DataStore)
                                              ├── RealESRGANWorkerManager (WorkManager)
                                              └── InputImageBus (shared images)
```

- **One activity.** `MainActivity` owns the Compose tree and receives
  `ACTION_SEND` intents. `InputImageBus` hands the shared image to the view
  model.
- **Manual DI.** `AppGraph` is created once in `SuperImageApplication`. There
  is no service locator framework.
- **UDF.** `HomeViewModel` exposes one `StateFlow<HomeUiState>`. Screens send
  events up and never change state directly.
- **Persistence.** `SettingsRepository` wraps one Preferences DataStore
  (`settings`): theme mode, output format, model, version code and the
  changelog flag.

## Upscaling flow

1. `HomeViewModel` copies the picked image into `noBackupFilesDir/temp_images`
   and reads its bounds.
2. `RealESRGANWorkerManager` enqueues one unique `CoroutineWorker`
   (`resrgan_upscale`) and follows it with `WorkManager.getWorkInfoByIdFlow`.
3. `RealESRGANWorker`:
   - checks the image bounds and the heap budget before decoding,
   - decodes the image, applies EXIF rotation and flattens alpha on white,
   - runs `RealESRGAN.runUpscaling` on `Dispatchers.IO` with a foreground
     notification and a progress collector scoped to the call,
   - writes the result to MediaStore with `IS_PENDING` on Android 10+ (or to
     `Pictures/Salvia` with a media scan below that),
   - recycles both bitmaps in `finally`.
4. The worker reports progress, the output URI and the execution time through
   `WorkManager` data. Errors are integer codes shared with the native layer.

## Native layer

`realesrgan_jni.cpp` validates the model buffer, locks both bitmaps and checks
their format (`RGBA_8888`) and size before running inference. `ImageTileInterpreter`
tries Vulkan, then OpenCL, then the CPU. Progress and cancellation calls into
Kotlin cache their class and method lookups and delete local references.

## Error codes

| Code | Meaning |
| --- | --- |
| 0 | Unknown |
| 1 | Model failed to load |
| 2 | No usable backend |
| 3 | Bitmap pixels could not be locked |
| 4 | Out of memory |
| 5 | Unreadable input image |
| 6 | Output could not be saved |
