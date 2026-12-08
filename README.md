# Salvia-UPSXLR

**پروژهٔ مستقل اندروید برای بزرگ‌نمایی تصویر با هوش مصنوعی (AI Image Upscaling)**

این مخزن، یک fork/derivative مستقل و خصوصی بر پایهٔ معماری متن‌باز SuperImage نسخهٔ **1.3.4** است. هدف این مرحله، تثبیت baseline فنی، حفظ دقیق معماری موجود و ثبت صریح نواقص و کارهای باقی‌مانده است؛ نه ادعای آماده‌بودن برای انتشار.

## مشخصات baseline

| مشخصه | مقدار |
|---|---|
| Package ID پایه | `com.zhenxiang.superimage` |
| نسخهٔ پایه | `1.3.4 (134)` |
| minSdk / targetSdk / compileSdk | `24 / 33 / 33` |
| ABI مشاهده‌شده در APK | `arm64-v8a`, `armeabi-v7a` |
| UI | Kotlin + Jetpack Compose |
| کار پس‌زمینه | AndroidX WorkManager |
| مدل‌ها | Real-ESRGAN ×2، ×4، ×4 Anime |
| Native runtime | C++17 + JNI + MNN + Eigen |
| GPU backend | Vulkan با fallback تعریف‌شدهٔ OpenCL |
| فرمت خروجی پایه | PNG / JPEG |
| مجوز upstream | GNU GPL v3.0 |

## ساختار مخزن

- `upstream/` — سورس اصلی SuperImage در قالب Git submodule، دقیقاً pin شده روی commit نسخهٔ 1.3.4.
- `docs/ARCHITECTURE.md` — معماری لایه‌ای، اجزای نرم‌افزار و جریان داده.
- `docs/REVERSE_ENGINEERING.md` — شواهد استخراج‌شده از APK و تطبیق با upstream.
- `docs/ROADMAP.md` — نواقص، اولویت‌ها و معیار پذیرش.
- `docs/BUILD.md` — راه‌اندازی submoduleها و build baseline.
- `docs/PRIVACY.md` — رفتار telemetry و تصمیم‌های حریم خصوصی.
- `patches/` — اصلاحات قابل‌ردیابی که روی سورس pin‌شده اعمال می‌شوند.
- `scripts/` — bootstrap، اعمال patch و build.
- `artifacts/` — فقط metadata و hash فایل مبنا؛ فایل APK حجیم در Git history قرار نمی‌گیرد.

> کد کامل upstream پس از clone با submodule در مسیر `upstream/` در دسترس خواهد بود. تغییرات اختصاصی این مخزن در `patches/` نگهداری می‌شوند تا baseline اصلی دست‌نخورده و قابل‌مقایسه بماند.

## شروع کار

```bash
git clone --recurse-submodules https://github.com/SaliSalvia/Salvia-UPSXLR.git
cd Salvia-UPSXLR
./scripts/verify-upstream.sh
./scripts/apply-patches.sh
./scripts/build-free-release.sh
```

خروجی baseline در مسیر زیر ایجاد می‌شود:

```
upstream/app/build/outputs/apk/free/release/app-free-release.apk
```

جزئیات محیط build، وابستگی‌های native و وضعیت پشتیبانی سخت‌افزار در [راهنمای build](docs/BUILD.md) آمده است.

## وضعیت انتشار

<badge>NOT RELEASE READY</badge>

این مخزن در وضعیت مهندسی و تکمیل قرار دارد. پیش از هر انتشار باید دست‌کم موارد P0 و P1 در [نقشهٔ راه](docs/ROADMAP.md) اصلاح و روی دستگاه واقعی آزمایش شوند. صرفاً موفق‌شدن Gradle build، تأیید عملکرد پردازش تصویر محسوب نمی‌شود.

## اطلاعات مسئولیت و نام‌ها

- Maintainer:
- Contributors:
- Organization:
- Product display name:
- Support contact:

فیلدهای بالا عمداً خالی نگه داشته شده‌اند.

## مجوز و منشأ

این پروژه از سورس عمومی [Lucchetto/SuperImage](https://github.com/Lucchetto/SuperImage)، tag `v1.3.4`، مشتق شده است. اعلان‌های copyright و مجوز اصلی باید حفظ شوند. فایل کامل مجوز در [LICENSE](LICENSE) و جزئیات منشأ در [UPSTREAM.md](UPSTREAM.md) ثبت شده‌اند.
