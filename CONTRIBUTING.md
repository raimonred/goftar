<div dir="rtl">

# مشارکت در گفتار

از علاقه‌تان به «گفتار» ممنونیم. این پروژه یک برنامه اندرویدی متن‌باز و کاملاً آفلاین برای تبدیل گفتار فارسی و انگلیسی به متن و خواندن متن فارسی است.

## راه‌های مشارکت

- **گزارش باگ:** از قالب «گزارش باگ» در بخش Issues استفاده کنید؛ مدل گوشی، نسخه اندروید، نسخه گفتار و مراحل بازتولید را بنویسید.
- **پیشنهاد قابلیت:** از قالب «پیشنهاد قابلیت» استفاده کنید و مسئله‌ای را که حل می‌کند توضیح دهید.
- **بهبود ترجمه و متن فارسی:** از قالب «بهبود ترجمه» استفاده کنید.
- **کد:** اول یک Issue باز کنید تا تغییر قبل از پیاده‌سازی هماهنگ شود؛ تغییرات کوچک و متمرکز راحت‌تر بررسی می‌شوند.

## ساخت از سورس

پیش‌نیازها و مراحل ساخت در بخش «ساخت از سورس» [README](README.md) آمده است. کتابخانه نیتیو (`libtinyasr_jni.so`) داخل مخزن نیست و با `./native/build-native.sh` ساخته می‌شود (Rust + Android NDK لازم دارد).

## قوانین مهم پروژه

- برنامه باید **کاملاً آفلاین** بماند؛ افزودن مجوز اینترنت یا ارسال صدا/متن به سرور بدون بحث و تأیید صریح پذیرفته نمی‌شود.
- مدل‌های تشخیص گفتار و پیکربندی آن‌ها را بدون دلیل فنی روشن و تست روی گوشی واقعی تغییر ندهید.
- مجوز مدل‌ها و وابستگی‌ها را بررسی کنید؛ جزئیات در [NOTICE](NOTICE) است. مدل شنوا و داده eSpeak NG تحت GPL-3.0-or-later هستند، در حالی که کد برنامه Apache-2.0 است.
- متن فارسی باید راست‌به‌چپ و خوانا باشد و اعداد فارسی درست نمایش داده شوند.
- هیچ قابلیتی را در مستندات ادعا نکنید که در نسخه منتشرشده وجود ندارد.

## Pull Request

- توضیح دهید چه چیزی و چرا تغییر کرده و چطور تست شده است (مدل گوشی و نسخه اندروید).
- اگر رابط کاربری تغییر کرده، اسکرین‌شات واقعی از گوشی ضمیمه کنید.
- تغییرات نامرتبط را در یک PR قاطی نکنید.

</div>

---

# Contributing to Goftar

Thanks for your interest in Goftar, a fully offline open-source Android app for Persian/English speech-to-text and Persian text-to-speech.

- **Bugs / features / translations:** use the issue templates and include device model, Android version and Goftar version.
- **Code:** open an issue first so the change can be agreed before implementation; small, focused changes are easier to review.
- **Build:** see "Build from source" in the [README](README.md). The native library is not committed; build it with `./native/build-native.sh` (Rust + Android NDK).
- **Offline-first is a hard rule:** no internet permission and no sending audio/text to a server without explicit discussion and approval.
- Check model/dependency licenses before changing distribution; see [NOTICE](NOTICE). The Shenava model and eSpeak NG data are GPL-3.0-or-later while the app code is Apache-2.0.
- In pull requests, explain what changed, why, and how it was tested on a real device.
