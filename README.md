# SalviaUPXLR

SalviaUPXLR is an offline Android image upscaler powered by
[Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN) and
[MNN](https://github.com/alibaba/MNN). Every image is processed locally on your
device—nothing is uploaded—and saved to `Pictures/SalviaUPXLR`.

Created by **Salar Farzaneh** · [GitHub](https://github.com/SaliSalvia/SalviaUPXLR)

## Features

- Three bundled Real-ESRGAN models: **2× Plus**, **4× Plus**, and **4× Plus Anime**
- Output formats: **PNG**, **JPEG**, and **WebP (lossless)** with buffered I/O
- Interactive **Before / After** comparison slider with pinch-zoom and pan
- Persistent **batch queue** with cancel, retry, and thermal monitoring
- Offline **history** with model filters and quick compare
- Optimized MNN engine: shader cache, persistent GPU session reuse, adaptive tiles up to `256px`, and double-buffered CPU/GPU overlap
- **Quick Speed Test** in Settings to rank Vulkan, OpenCL, and CPU backends on your device
- Bilingual **English (LTR)** and **Persian (RTL)** interface with bundled **Vazirmatn** font
- Charcoal Black, Cosmic Violet, and Glowing Ember Orange Material 3 design

## Build & GitHub Actions

Full native APKs (`arm64-v8a` and `armeabi-v7a` with all three `.mnn` models) are
built automatically by `.github/workflows/android-build.yml`. See
[docs/BUILD.md](docs/BUILD.md) for submodule setup, dual-mode builds, and APK
verification.

```bash
git clone --recurse-submodules https://github.com/SaliSalvia/SalviaUPXLR.git
./gradlew :app:assembleDebug :app:assembleRelease
```

## Repository Layout

| Path | Contents |
| --- | --- |
| `app/` | Jetpack Compose UI, ViewModel, Room DB, batch worker, settings, themes |
| `realesrgan/android/` | Dual-mode Kotlin wrapper (native JNI + preview fallback) and conditional CMake build |
| `realesrgan/core/` | C++ MNN/Eigen upscaling engine, shader cache, double-buffering, JNI bridge |
| `shared/` | Shared models (output formats, changelog) |
| `common-models/` | Shared identifier utilities |
| `scripts/verify-apk.sh` | Verifies package IDs, ABIs, `.so` libs, `.mnn` models, and changelog |
| `.github/workflows/` | Automated Android CI build and artifact upload |
| `docs/` | Architecture, build, and privacy documentation |

## Credits & License

Made by **Salar Farzaneh** ([SaliSalvia/SalviaUPXLR](https://github.com/SaliSalvia/SalviaUPXLR)).
Based on [SuperImage](https://github.com/Lucchetto/SuperImage) by Zhenxiang Chen
(GPL-3.0). Real-ESRGAN by Xintao Wang. MNN by Alibaba. Licensed under GPL-3.0;
see [LICENSE](LICENSE).

---

## SalviaUPXLR (فارسی)

**SalviaUPXLR** یک اپلیکیشن آفلاین اندروید برای بزرگ‌نمایی و افزایش وضوح تصاویر
با استفاده از **Real-ESRGAN** و **MNN** است. تمام پردازش‌ها روی خود گوشی انجام
می‌شود و هیچ تصویری به اینترنت ارسال نمی‌شود. خروجی‌ها در پوشهٔ
`Pictures/SalviaUPXLR` ذخیره می‌شوند.

**ساخته شده توسط سالار فرزانه** · [لینک گیت‌هاب](https://github.com/SaliSalvia/SalviaUPXLR)

### امکانات

- سه مدل کامل: **2× Plus**، **4× Plus** و **4× Plus Anime**
- خروجی **PNG**، **JPEG** و **WebP بدون افت کیفیت** با ذخیره‌سازی بافرشدهٔ سریع
- **اسلایدر مقایسهٔ قبل و بعد** با زوم دوانگشتی و جابه‌جایی
- **صف پردازش دسته‌ای** پایدار با امکان لغو، تلاش مجدد و پایش دما
- **تاریخچهٔ آفلاین** خروجی‌ها با فیلتر مدل
- موتور بهینه‌شده: کش شیدر MNN، استفادهٔ مجدد از نشست GPU، تایل پویا تا `256px` و هم‌پوشانی CPU/GPU
- **تست سرعت کوتاه** در تنظیمات برای رتبه‌بندی Vulkan، OpenCL و CPU
- رابط کاربری دوزبانهٔ **انگلیسی (LTR)** و **فارسی (RTL)** با فونت **Vazirmatn**
- تم مشکی ذغالی، بنفش ویولت کهکشانی و نارنجی ذغال سرخ

### بیلد با GitHub Actions

فایل‌های APK نهایی (شامل هر دو معماری `arm64-v8a` و `armeabi-v7a` و هر ۳ مدل
`.mnn`) به‌صورت خودکار توسط `.github/workflows/android-build.yml` ساخته و در بخش
Artifacts آپلود می‌شوند. برای جزئیات کامل [docs/BUILD.md](docs/BUILD.md) را ببینید.
