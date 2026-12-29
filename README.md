# گفتار | Goftar

**تبدیل گفتار به متن فارسی و انگلیسی، کاملاً آفلاین و روی خود گوشی** — با مدل متن‌باز [TinyASR](https://github.com/dkaraush/tinyasr) تلگرام. بدون اینترنت، بدون حساب کاربری، بدون ارسال صدا به هیچ سروری.

| صفحه اصلی | متن زنده روی برنامه‌ها | تایپ شناور |
|---|---|---|
| ![صفحه اصلی](docs/screenshots/01-home.png) | ![متن زنده](docs/screenshots/02-live-captions.png) | ![تایپ شناور](docs/screenshots/03-floating-dictation.png) |

> تصاویر بالا موکاپ رابط کاربری‌اند (بر اساس چیدمان و رنگ واقعی برنامه)، نه اسکرین‌شات گرفته‌شده از گوشی.

## امکانات

- 🎤 **دیکته زنده**: صحبت کن، متن همان لحظه نوشته می‌شود (فارسی و English).
- 🎵🎬 **فایل صوتی و ویدیو**: گفتار فایل را به متن تبدیل می‌کند.
- 📺 **صدای گوشی**: زیرنویس زنده روی ویدیو، پادکست و پیام صوتی برنامه‌های دیگر (بعضی برنامه‌ها اجازه برداشتن صدا نمی‌دهند).
- ⌨️ **تایپ شناور**: دکمه میکروفون شناور در همه برنامه‌ها؛ متن با دستیار دسترس‌پذیری «گفتار» مستقیم درج می‌شود، وگرنه در کلیپ‌بورد کپی می‌شود.
- کپی، ارسال و ذخیره متن (`.txt`)؛ انتخاب زبان فارسی/English.

## نصب

از بخش [Releases](../../releases) فایل `goftar-v1.0.apk` را دانلود و نصب کن.
- اندروید ۱۰ به بالا، فقط پردازنده arm64 (بیشتر گوشی‌های امروزی).
- حجم حدود ۳۴ مگابایت (مدل فارسی+انگلیسی داخل خود برنامه است).
- اگر Play Protect هشدار داد، «اسکن» یا «نصب به هر حال» را بزن؛ Play Protect را خاموش نکن.

## حریم خصوصی و مجوزها

برنامه **مجوز اینترنت ندارد** و هیچ صدا یا متنی از گوشی بیرون نمی‌رود؛ همه پردازش روی خود دستگاه است.

| مجوز | چرا |
|---|---|
| میکروفون | دیکته زنده و تایپ شناور |
| نمایش روی برنامه‌های دیگر | نوار متن زنده و دکمه شناور |
| سرویس پیش‌زمینه + اعلان | ادامه متن زنده/شناور وقتی برنامه در پس‌زمینه است |
| دسترس‌پذیری (اختیاری) | فقط درج متن تایپ شناور در فیلد متن؛ بدون آن متن کپی می‌شود |

## ساخت از سورس

پیش‌نیازها: JDK 17، Android SDK (build-tools 34.0.0 و platform android-34)، Kotlin 2.x (`kotlinc`).

مدل گفتار، فایل VAD و کتابخانه نیتیو (`libtinyasr_jni.so`) فایل باینری‌اند و داخل مخزن نیستند؛ قبل از ساخت این دو قدم را انجام بده:

```bash
# ۱) دانلود مدل فارسی+انگلیسی و Silero VAD از مخزن رسمی TinyASR در Hugging Face
#    (با بررسی SHA-256؛ خروجی در app/src/main/assets/)
./scripts/fetch-assets.sh

# ۲) ساخت کتابخانه نیتیو (Rust + Android NDK لازم دارد؛ جزئیات داخل خود اسکریپت)
./native/build-native.sh
```

بعد ساخت APK:

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export KOTLINC=/path/to/kotlinc/bin/kotlinc   # یا kotlinc در PATH
./build-apk.sh
# خروجی: build/manual/goftar-v1.0.apk (امضای دیباگ)
```

پروژه Gradle هم دارد (`settings.gradle.kts` / `app/build.gradle.kts`، AGP 8.5.2 و Kotlin 2.0.20) و با Android Studio باز می‌شود؛ برای آن هم اول همان دو قدم بالا (مدل + نیتیو) لازم است.

## اعتبار و مجوز

- مدل و کتابخانه [tinyasr](https://github.com/dkaraush/tinyasr) و مدل‌های [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) — Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad) — MIT
- جزئیات در فایل [NOTICE](NOTICE)

کد این برنامه تحت [Apache License 2.0](LICENSE) منتشر می‌شود.

---

# Goftar (English)

**Offline Persian & English speech-to-text for Android**, powered by Telegram's open-source [TinyASR](https://github.com/dkaraush/tinyasr) model. No internet, no account, no audio ever leaves the phone. The UI is Persian (RTL) with an English language option for recognition.

## Features

- 🎤 **Live dictation** — text appears as you speak (Persian / English).
- 🎵🎬 **Audio & video files** — transcribe a file to text.
- 📺 **Phone audio captions** — live captions over other apps' video, podcasts and voice messages (some apps block audio capture).
- ⌨️ **Floating dictation** — a floating mic button in any app; text is inserted via the optional Goftar accessibility service, or copied to the clipboard.
- Copy, share and save text (`.txt`).

Screenshots above are UI mockups based on the app's real layout and colors, not device captures.

## Install

Download `goftar-v1.0.apk` from [Releases](../../releases). Android 10+, arm64 only, ~34 MB (the fa+en model is bundled). If Play Protect warns, choose "Scan" / "Install anyway" — don't disable Play Protect.

## Privacy & permissions

The app has **no internet permission**; all recognition runs on-device. Permissions: microphone (dictation), draw-over-other-apps (caption bar & floating button), foreground service + notifications (keep captions/floating alive), optional accessibility (only to insert dictated text).

## Build from source

Requires JDK 17, Android SDK (build-tools 34.0.0, platform android-34) and Kotlin 2.x.

The speech model, the VAD file and the native library (`libtinyasr_jni.so`) are binaries and are **not committed** to this repository. Before building, run these two steps:

```bash
# 1) Download the en+fa model and Silero VAD from the official
#    TelegramMessenger/TinyASR repo on Hugging Face (SHA-256 verified;
#    files land in app/src/main/assets/)
./scripts/fetch-assets.sh

# 2) Build the native library (needs Rust + Android NDK; see the script)
./native/build-native.sh
```

Then build the APK:

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export KOTLINC=/path/to/kotlinc/bin/kotlinc
./build-apk.sh   # -> build/manual/goftar-v1.0.apk (debug-signed)
```

A Gradle project (AGP 8.5.2, Kotlin 2.0.20) is included for Android Studio; it needs the same two steps above (model + native library) first.

## Credits & license

- [tinyasr](https://github.com/dkaraush/tinyasr) library and [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) models — Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad) — MIT
- See [NOTICE](NOTICE) for details.

This app's code is released under the [Apache License 2.0](LICENSE).
