# Salvia UPSXLR

Salvia is an Android app that enlarges and sharpens photos on the phone with
[Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN) and
[MNN](https://github.com/alibaba/MNN). Nothing is uploaded. The work runs in a
background job and the result lands in `Pictures/Salvia`.

## Features

- Three models: 2× Plus, 4× Plus and 4× Plus Anime
- PNG or JPEG output
- Progress and result notifications, cancel and retry
- Light, dark and system themes
- English and Persian (RTL) interface
- Receives images shared from other apps

## Build

The APK is built by GitHub Actions. See [docs/BUILD.md](docs/BUILD.md) for the
local steps and the workflow details.

```bash
./gradlew :app:assembleDebug
```

## Layout

| Path | What it holds |
| --- | --- |
| `app/` | Android app: UI, view model, worker, settings |
| `realesrgan/android/` | Kotlin wrapper for the native library |
| `realesrgan/core/` | C++ upscaling code and JNI bridge |
| `shared/` | Models shared between modules |
| `common-models/` | Small shared helpers |
| `docs/` | Architecture, build and privacy notes |

## Credits

Based on [SuperImage](https://github.com/Lucchetto/SuperImage) by Zhenxiang Chen
(GPL-3.0). Real-ESRGAN by Xintao Wang. MNN by Alibaba. This fork keeps the
same licence; see [LICENSE](LICENSE).
