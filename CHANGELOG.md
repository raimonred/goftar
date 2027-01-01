<div dir="rtl">

# تاریخچه تغییرات

همه تغییرات مهم «گفتار» در این فایل ثبت می‌شود. یادداشت کامل هر نسخه در بخش [Releases](../../releases) است.

## ۱٫۴

- مدل «شنوا» (Shenava-Rizeh v1.6) برای تشخیص دقیق‌تر گفتار فارسی، در کنار مدل کلاسیک TinyASR؛ هر دو فارسی و انگلیسی.
- متن‌به‌گفتار فارسی داخل برنامه با صدای مرد (گنجه‌ای) و زن (هانیه) روی sherpa-onnx، بدون نیاز به موتور گوگل.
- تنظیم سرعت و زیر و بمی صدا و ذخیره خروجی WAV.
- خواندن جریانی متن‌های طولانی بدون سکوت طولانی در شروع.
- رفع کرش تاریخچه و نمایش متن دقیق خطا در اجرای بعدی.

## ۱٫۳

- خروجی زیرنویس SRT زمان‌دار از گفتار فایل صوتی و ویدیو.
- تبدیل عددهای گفتاری فارسی به رقم و نشانه‌گذاری هوشمند.
- تاریخچه قابل جست‌وجو و بخش «درباره».
- رفع باگ پیاده‌سازی فایل (ریسمپلر صدا) و دیکدر داخلی AAC.

## ۱٫۰ تا ۱٫۲

- دیکته زنده فارسی و انگلیسی، پیاده‌سازی فایل صوتی و ویدیو، متن زنده روی برنامه‌های دیگر و تایپ شناور؛ کاملاً آفلاین و بدون مجوز اینترنت.

</div>

---

# Changelog

All notable changes to Goftar are recorded here; full notes are in [Releases](../../releases).

## 1.4

- Shenava model (Shenava-Rizeh v1.6) for more accurate Persian recognition alongside classic TinyASR; both support Persian and English.
- Built-in Persian text-to-speech with male (Ganji) and female (Haaniye) voices on sherpa-onnx, no Google engine needed.
- Speed/pitch controls and WAV export.
- Streaming long-text reading without a long initial silence.
- History crash fix and on-screen crash report on next launch.

## 1.3

- Timed SRT subtitle export from audio/video files.
- Persian spoken numbers converted to digits, smarter punctuation.
- Searchable history and About section.
- File-transcription resampler fix and bundled AAC decoder.

## 1.0–1.2

- Live Persian/English dictation, audio/video file transcription, live captions over other apps and floating dictation; fully offline, no internet permission.
