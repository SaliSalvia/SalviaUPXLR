# Salvia-UPSXLR

**پروژهٔ مستقل اندروید برای بزرگ‌نمایی تصویر با هوش مصنوعی (AI Image Upscaling)**

این مخزن، نسخهٔ مستقل و خصوصی برنامهٔ Android مبتنی بر سورس متن‌باز SuperImage است. کد، ماژول‌ها، UI، پردازش Native و مدل‌های نسخهٔ پایه بدون بازطراحی معماری حفظ شده‌اند. سورس Android در submodule با clone بازگشتی دریافت می‌شود و مستقیماً در Android Studio از پوشهٔ `upstream/` باز می‌شود. هدف این مرحله، تثبیت baseline فنی، حفظ دقیق معماری موجود و ثبت صریح نواقص و کارهای باقی‌مانده است؛ نه ادعای آماده‌بودن برای انتشار.

## مشخصات baseline

| مشخصه | مقدار |
|---|---|
| Package ID پایه | `com.zhenxiang.superimage` |
| نسخهٔ مبنای upstream | `1.3.4 (134)` |\n| نسخهٔ برنامهٔ مشتق‌شده | `1.3.5 (135)` |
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

- `upstream/` — خود پروژهٔ کامل Android شامل `app/`، ماژول‌های Kotlin، Compose، WorkManager، JNI/C++ و Gradle؛ با تمام submoduleهای MNN، Eigen و مدل‌های Real-ESRGAN، دقیقاً pin شده روی commit نسخهٔ 1.3.4.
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

خروجی APK نسخهٔ جدید (unsigned release، تا زمان تعریف کلید امضای شخصی) در پوشهٔ زیر ایجاد می‌شود:

```
upstream/app/build/outputs/apk/free/release/
```

جزئیات محیط build، وابستگی‌های native و وضعیت پشتیبانی سخت‌افزار در [راهنمای build](docs/BUILD.md) آمده است.

## وضعیت انتشار

**STATUS: ENGINEERING BUILD — NOT RELEASE READY**

این مخزن در وضعیت مهندسی و تکمیل قرار دارد. نسخهٔ هدف کد **135** و نام نسخه **1.3.5** است؛ شناسهٔ برنامه، سطح API، مدل‌ها و معماری اصلی حفظ می‌شوند. پیش از هر انتشار باید دست‌کم موارد P0 و P1 در [نقشهٔ راه](docs/ROADMAP.md) اصلاح و روی دستگاه واقعی آزمایش شوند. صرفاً موفق‌شدن Gradle build، تأیید عملکرد پردازش تصویر محسوب نمی‌شود.

## اطلاعات مسئولیت و نام‌ها

- Maintainer:
- Contributors:
- Organization:
- Product display name:
- Support contact:

فیلدهای بالا عمداً خالی نگه داشته شده‌اند.

## مجوز و منشأ

این پروژه از سورس عمومی [Lucchetto/SuperImage](https://github.com/Lucchetto/SuperImage)، tag `v1.3.4`، مشتق شده است. اعلان‌های copyright و مجوز اصلی باید حفظ شوند. فایل کامل مجوز در [LICENSE](LICENSE) و جزئیات منشأ در [UPSTREAM.md](UPSTREAM.md) ثبت شده‌اند.
