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

---

## سالویا UPSXLR

سالویا یک برنامهٔ اندروید برای بزرگ‌نمایی و واضح‌تر کردن عکس‌ها روی خود گوشی است.
پردازش با Real-ESRGAN و MNN انجام می‌شود. هیچ تصویری به اینترنت فرستاده نمی‌شود.
نتیجه در پوشهٔ `Pictures/Salvia` ذخیره می‌شود.

### امکانات

- سه مدل: ۲× Plus، ۴× Plus و ۴× Anime
- خروجی PNG یا JPEG
- نمایش پیشرفت در نوتیفیکیشن، با امکان لغو و تلاش دوباره
- تم روشن، تیره و هم‌راه با سیستم
- رابط کاربری انگلیسی و فارسی (راست‌به‌چپ)
- دریافت عکس از برنامه‌های دیگر با «اشتراک‌گذاری»

### ساخت

فایل APK با GitHub Actions ساخته می‌شود. برای ساخت محلی:

```bash
./gradlew :app:assembleDebug
```

### ساختار

| مسیر | محتوا |
| --- | --- |
| `app/` | رابط کاربری، ViewModel، کارگر پس‌زمینه و تنظیمات |
| `realesrgan/android/` | پوشش کاتلین برای کتابخانهٔ بومی |
| `realesrgan/core/` | کد C++ و پل JNI |
| `shared/` و `common-models/` | مدل‌های مشترک |
| `docs/` | معماری، ساخت و حریم خصوصی |

### اعتبارها

این پروژه بر پایهٔ [SuperImage](https://github.com/Lucchetto/SuperImage) ساخته شده
(Chen Zhenxiang، پروانهٔ GPL-3.0). Real-ESRGAN از Xintao Wang و MNN از Alibaba است.
پروانهٔ این مخزن هم GPL-3.0 است؛ [LICENSE](LICENSE) را ببینید.
