<div align="center">

# Salvia-UPSXLR
### پروژه مهندسی و تثبیت خط پایه بزرگ‌نمایی تصویر با هوش مصنوعی

**محیط اندرویدی مبتنی بر SuperImage برای بررسی و توسعه مسیر پردازش تصویر با مدل‌های Real-ESRGAN و Runtime بومی.**

![Android](https://img.shields.io/badge/Android-Kotlin%20%7C%20Compose-3DDC84?logo=android&logoColor=white)
![Native](https://img.shields.io/badge/Native-C%2B%2B17-00599C?logo=cplusplus&logoColor=white)
![Models](https://img.shields.io/badge/Models-Real--ESRGAN-7F52FF)
![License](https://img.shields.io/badge/Upstream-GPL--3.0-blue)

</div>

---

## معرفی

**Salvia-UPSXLR** یک مخزن خصوصی برای تثبیت، مستندسازی و توسعه کنترل‌شده یک برنامه اندرویدی بزرگ‌نمایی تصویر با هوش مصنوعی است. خط پایه پروژه از سورس متن‌باز **SuperImage** استفاده می‌کند و ساختار Android، ماژول‌های پردازش Native، مدل‌ها و وابستگی‌های اصلی را از طریق Submoduleهای نسخه‌بندی‌شده نگهداری می‌کند.

هدف این مرحله، حفظ قابلیت بازتولید Build و ثبت دقیق وضعیت upstream و تغییرات اختصاصی است؛ این مخزن در README فعلی خود را محصول مستقل آماده انتشار معرفی نمی‌کند.

## خط پایه فنی

| مشخصه | مقدار مستندشده |
|---|---|
| برنامه مبنا | SuperImage نسخه 1.3.4 |
| نسخه مشتق‌شده ثبت‌شده | 1.3.5 |
| Package ID پایه | com.zhenxiang.superimage |
| حداقل / هدف / Compile SDK | 24 / 33 / 33 |
| ABI مشاهده‌شده | arm64-v8a و armeabi-v7a |
| رابط کاربری | Kotlin و Jetpack Compose |
| پردازش پس‌زمینه | AndroidX WorkManager |
| مدل‌ها | Real-ESRGAN ×2، ×4 و ×4 Anime |
| Native Runtime | C++17، JNI، MNN و Eigen |
| مسیر شتاب‌دهی | Vulkan با مسیر جایگزین تعریف‌شده OpenCL |
| خروجی | PNG و JPEG |

این جدول خط پایه ثبت‌شده در مخزن را توصیف می‌کند؛ پشتیبانی واقعی هر قابلیت باید با Submoduleها، تنظیمات Build و آزمون روی دستگاه تأیید شود.

## معماری مخزن

~~~text
Salvia-UPSXLR/
├── upstream/                 # سورس Android در Submodule
├── docs/
│   ├── ARCHITECTURE.md       # معماری و جریان داده
│   ├── REVERSE_ENGINEERING.md# تطبیق شواهد APK و سورس
│   ├── ROADMAP.md            # نواقص و معیار پذیرش
│   ├── BUILD.md              # راهنمای آماده‌سازی و Build
│   └── PRIVACY.md            # حریم خصوصی و تله‌متری
├── patches/                  # تغییرات قابل ردیابی
├── scripts/                  # Bootstrap و Build
└── artifacts/                # فراداده و شواهد Build
~~~

## آماده‌سازی سورس

برای دریافت مخزن و Submoduleها:

~~~bash
git clone --recurse-submodules https://github.com/SaliSalvia/Salvia-UPSXLR.git
cd Salvia-UPSXLR
git submodule update --init --recursive
~~~

برای به‌روزرسانی Submoduleها، نسخه و Commit موردنظر را قبل از ثبت تغییر بررسی کنید. به‌روزرسانی بدون Pin کردن نسخه می‌تواند قابلیت بازتولید Build را از بین ببرد.

## ساخت برنامه

راهنمای دقیق ابزارها، نسخه NDK، CMake، SDK و مراحل ساخت در فایل docs/BUILD.md قرار دارد. پروژه بر پایه Gradle و Android Studio ساخته می‌شود و سورس اصلی برنامه از مسیر upstream در دسترس قرار می‌گیرد.

هر Patch باید مستقل، قابل بازبینی و سازگار با نسخه دقیق upstream باشد. تغییر مستقیم در Submodule بدون ثبت Commit و منشأ آن توصیه نمی‌شود.

## راهبرد توسعه

اولویت‌های فنی این مخزن عبارت‌اند از:

1. تثبیت Build قابل بازتولید برای خط پایه.
2. مستندسازی جریان تصویر از UI تا JNI و Runtime پردازش.
3. ثبت دقیق تفاوت‌های APK مبنا با سورس و Patchها.
4. بررسی حافظه، عملکرد و پایداری پردازش روی دستگاه واقعی.
5. ارزیابی جداگانه مسیر CPU و GPU و رفتار Fallback.
6. بررسی حریم خصوصی، تله‌متری و مجوزهای وابستگی‌ها.
7. تعیین معیار پذیرش برای هر قابلیت پیش از اعلام آمادگی انتشار.

## وضعیت و محدودیت‌ها

- این مخزن در وضعیت **تثبیت خط پایه و توسعه** توصیف شده است، نه انتشار نهایی تأییدشده.
- وجود مدل یا Backend در ساختار پروژه، تضمین‌کننده فعال‌شدن آن روی هر دستگاه نیست.
- عملکرد GPU به پشتیبانی درایور، ABI، دستگاه و نسخه وابستگی‌ها وابسته است.
- پیش از مقایسه کیفیت، ورودی و خروجی باید با تنظیمات یکسان و معیارهای قابل تکرار ارزیابی شوند.

## حقوق مؤلف و مجوز

این پروژه مبتنی بر سورس متن‌باز SuperImage با مجوز GNU GPL v3.0 است. حفظ اعلان‌های حقوق مؤلف، مجوز GPL، اعلان‌های وابستگی و شرایط بازتوزیع الزامی است. تغییرات اختصاصی نباید مالکیت کد بالادستی را به‌اشتباه به سازنده این مخزن نسبت دهند.

برای جزئیات، فایل LICENSE و اسناد upstream را بررسی کنید. این مخزن خصوصی است و انتشار آن یا خروجی‌های مشتق‌شده باید با بررسی مجوز و سیاست انتشار انجام شود.

---

<div align="center">

**Salvia-UPSXLR — تثبیت فنی پیش از توسعه محصول؛ با منشأ کد و وضعیت شواهد روشن.**

مخزن خصوصی: [SaliSalvia/Salvia-UPSXLR](https://github.com/SaliSalvia/Salvia-UPSXLR)

</div>