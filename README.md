<div dir="rtl">

# گفتار | Goftar

### گفتار فارسی، کاملاً آفلاین روی گوشی شما

![گفتار نسخه ۱٫۴](docs/images/goftar-v1.4-banner.svg)

**گفتار** یک برنامه اندرویدی متن‌باز برای تبدیل گفتار فارسی و انگلیسی به متن و خواندن متن فارسی است؛ همه‌چیز روی خود گوشی انجام می‌شود. بدون اینترنت، بدون حساب کاربری و بدون ارسال صدا یا متن به هیچ سروری.

> 🔒 **حریم خصوصی در طراحی:** برنامه مجوز اینترنت ندارد؛ صدای شما از گوشی بیرون نمی‌رود.

**نسخه فعلی: ۱٫۴** · اندروید ۱۰ به بالا · فقط پردازنده arm64 · حجم حدود ۱۱۳ مگابایت

[دانلود از بخش Releases](../../releases) · [English version below](#goftar-english)

---

## چرا گفتار؟

- 🧠 **مدل «شنوا»** برای تشخیص دقیق‌تر گفتار فارسی، در کنار مدل کلاسیک TinyASR
- 🔊 **متن‌به‌گفتار فارسی** با صدای مرد و زن، داخل خود برنامه و بدون نیاز به موتور گوگل
- 🎙️ **دیکته زنده** فارسی و انگلیسی با میکروفون
- 🎬 **خروجی زیرنویس SRT** از گفتار فایل صوتی و ویدیو
- 📺 **متن زنده روی برنامه‌های دیگر** و تایپ شناور در همه برنامه‌ها
- 🔒 **کاملاً آفلاین**؛ بدون اینترنت و بدون سرور

## تصاویر برنامه

| دیکته با مدل شنوا | متن‌به‌گفتار فارسی | زیرنویس SRT | متن زنده و تایپ شناور |
|---|---|---|---|
| <img src="docs/images/01-home-dictation-shenava.svg" width="220" alt="دیکته با مدل شنوا"> | <img src="docs/images/02-text-to-speech.svg" width="220" alt="متن‌به‌گفتار فارسی"> | <img src="docs/images/03-srt-subtitle.svg" width="220" alt="زیرنویس SRT"> | <img src="docs/images/04-live-captions-floating.svg" width="220" alt="متن زنده و تایپ شناور"> |

## امکانات

### 🎙️ تبدیل گفتار به متن

- دیکته زنده با میکروفون؛ متن هنگام صحبت نوشته می‌شود.
- انتخاب مدل تشخیص: **شنوا** (Shenava-Rizeh v1.6، دقیق‌تر برای فارسی) یا **کلاسیک** (TinyASR)؛ هر دو فارسی و انگلیسی را پشتیبانی می‌کنند.
- پیاده‌سازی گفتار فایل صوتی و ویدیو به متن.
- تبدیل عددهای گفته‌شده به رقم و نشانه‌گذاری هوشمند فارسی.
- تاریخچه قابل جست‌وجو از متن‌های قبلی.
- کپی، ارسال و ذخیره متن (`.txt`).

### 🎬 خروجی زیرنویس SRT

- ساخت زیرنویس فارسی زمان‌دار (**SRT**) از گفتار فایل صوتی و ویدیو.
- مناسب برای ویدیوها، پادکست‌ها و فایل‌های آموزشی.

### 🔊 متن‌به‌گفتار فارسی

- خواندن متن فارسی با دو صدای داخلی: **مرد** (گنجه‌ای، Piper) و **زن** (هانیه، Mimic3) روی موتور sherpa-onnx.
- بدون نیاز به صدای فارسی گوشی یا موتور متن‌به‌گفتار گوگل.
- تنظیم سرعت خواندن و زیر و بمی صدا.
- ذخیره صدای ساخته‌شده به‌صورت فایل **WAV**.
- خواندن متن‌های طولانی و چندپاراگرافی به‌صورت جریانی؛ بدون سکوت طولانی در شروع.

### 📺 متن زنده روی برنامه‌های دیگر

- زیرنویس زنده روی ویدیو، پادکست و پیام صوتی برنامه‌های دیگر (بعضی برنامه‌ها اجازه برداشتن صدا نمی‌دهند).
- **تایپ شناور:** دکمه میکروفون شناور در همه برنامه‌ها؛ درج خودکار متن با دستیار دسترس‌پذیری «گفتار» یا کپی در کلیپ‌بورد.

## نصب

از بخش [Releases](../../releases) آخرین فایل APK را دانلود و نصب کنید؛ نصب روی نسخه قبلی ممکن است و حذف نصب لازم نیست.

- اندروید ۱۰ به بالا، فقط پردازنده **arm64** (بیشتر گوشی‌های امروزی).
- حجم حدود ۱۱۳ مگابایت (دو مدل تشخیص گفتار + دو صدای فارسی + موتور متن‌به‌گفتار داخل برنامه است).
- اگر Play Protect هشدار داد، «اسکن» یا «نصب به هر حال» را بزنید؛ Play Protect را خاموش نکنید.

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

مدل‌های گفتار و صداهای فارسی در `app/src/main/assets/` قرار دارند. کتابخانه نیتیو (`libtinyasr_jni.so`) فایل باینری است و داخل مخزن نیست؛ قبل از ساخت آن را بسازید:

```bash
# ساخت کتابخانه نیتیو (Rust + Android NDK لازم دارد؛ جزئیات داخل خود اسکریپت)
./native/build-native.sh
```

بعد ساخت APK:

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export KOTLINC=/path/to/kotlinc/bin/kotlinc   # یا kotlinc در PATH
./build-apk.sh
# خروجی: build/manual/goftar-v1.4.apk (امضای دیباگ)
```

پروژه Gradle هم دارد (`settings.gradle.kts` / `app/build.gradle.kts`) و با Android Studio باز می‌شود.

## تاریخچه نسخه‌ها

- **۱٫۴** — مدل شنوا، متن‌به‌گفتار فارسی با صدای مرد و زن داخل برنامه، خواندن جریانی متن طولانی و رفع کرش تاریخچه.
- **۱٫۳** — خروجی SRT، تبدیل هوشمند عددهای فارسی، تاریخچه قابل جست‌وجو و بخش درباره.
- **۱٫۰** — دیکته زنده فارسی و انگلیسی، پیاده‌سازی فایل، متن زنده روی برنامه‌های دیگر و تایپ شناور.

جزئیات هر نسخه در بخش [Releases](../../releases) آمده است.

## اعتبار و مجوز

- مدل شنوا: [Shenava-Rizeh v1.6](https://huggingface.co/Reza2kn/Shenava-Rizeh-v1.6) — GPL-3.0-or-later
- کتابخانه و مدل [tinyasr](https://github.com/dkaraush/tinyasr) و مدل‌های [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) — Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad) — MIT
- موتور متن‌به‌گفتار [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) — Apache License 2.0
- صدای مرد Piper `fa_IR-ganji_adabi-medium` — CC0؛ صدای زن Mimic3 `fa-haaniye_low`
- داده تلفظ [eSpeak NG](https://github.com/espeak-ng/espeak-ng) — GPL-3.0-or-later
- جزئیات کامل در فایل [NOTICE](NOTICE)

کد این برنامه تحت [Apache License 2.0](LICENSE) منتشر می‌شود. توجه: مدل شنوا و داده eSpeak NG تحت GPL-3.0-or-later هستند؛ برای توزیع عمومی به شرایط آن‌ها توجه کنید.

## حمایت

⭐ اگر گفتار برایتان مفید بود، با ستاره دادن در گیت‌هاب از پروژه حمایت کنید:
[github.com/raimonred/goftar](https://github.com/raimonred/goftar)

سازنده: **AmmAR** · گیت‌هاب: [raimonred](https://github.com/raimonred) · ایکس: [raimon_red](https://x.com/raimon_red)

</div>

---

# Goftar (English)

### Persian speech, completely offline on your phone

**Goftar** is an open-source Android app for Persian and English speech-to-text and Persian text-to-speech — everything runs on the device itself. No internet, no account, and no audio or text is ever sent to a server.

> 🔒 **Privacy by design:** the app has no internet permission; your voice never leaves the phone.

**Current version: 1.4** · Android 10+ · arm64 only · ~113 MB

[Download from Releases](../../releases) · [نسخه فارسی در بالا](#گفتار--goftar)

---

## Why Goftar?

- 🧠 **Shenava model** for more accurate Persian speech recognition, alongside the classic TinyASR model
- 🔊 **Persian text-to-speech** with male and female voices, built into the app — no Google TTS needed
- 🎙️ **Live dictation** in Persian and English with the microphone
- 🎬 **SRT subtitle export** from audio and video files
- 📺 **Live captions over other apps** and floating dictation everywhere
- 🔒 **Fully offline**; no internet, no server

## Screenshots

| Dictation with Shenava | Persian text-to-speech | SRT subtitles | Live captions & floating typing |
|---|---|---|---|
| <img src="docs/images/01-home-dictation-shenava.svg" width="220" alt="Dictation with Shenava"> | <img src="docs/images/02-text-to-speech.svg" width="220" alt="Persian text-to-speech"> | <img src="docs/images/03-srt-subtitle.svg" width="220" alt="SRT subtitles"> | <img src="docs/images/04-live-captions-floating.svg" width="220" alt="Live captions and floating typing"> |

## Features

### 🎙️ Speech-to-text

- Live dictation with the microphone; text appears as you speak.
- Choose the recognition model: **Shenava** (Shenava-Rizeh v1.6, more accurate for Persian) or **Classic** (TinyASR); both support Persian and English.
- Transcribe audio and video files to text.
- Spoken Persian numbers converted to digits, with smart Persian punctuation.
- Searchable history of previous texts.
- Copy, share and save text (`.txt`).

### 🎬 SRT subtitle export

- Create timed Persian subtitles (**SRT**) from the speech in audio and video files.
- Handy for videos, podcasts and educational recordings.

### 🔊 Persian text-to-speech

- Reads Persian text with two built-in voices: **male** (Ganji, Piper) and **female** (Haaniye, Mimic3) on the sherpa-onnx engine.
- No need for a Persian voice on the phone or Google's TTS engine.
- Adjustable reading speed and pitch.
- Save the generated audio as a **WAV** file.
- Long, multi-paragraph texts are read in a streaming fashion, with no long silence at the start.

### 📺 Live text over other apps

- Live captions over other apps' video, podcasts and voice messages (some apps block audio capture).
- **Floating dictation:** a floating mic button in every app; text is inserted automatically via the Goftar accessibility service, or copied to the clipboard.

## Install

Download the latest APK from [Releases](../../releases) and install it; installing over a previous version works and uninstalling first is not required.

- Android 10+, **arm64** processors only (most modern phones).
- About 113 MB (two speech models + two Persian voices + the TTS engine are bundled).
- If Play Protect warns, choose "Scan" / "Install anyway" — don't disable Play Protect.

## Privacy & permissions

The app has **no internet permission** and no audio or text ever leaves the phone; all processing is on-device.

| Permission | Why |
|---|---|
| Microphone | Live dictation and floating dictation |
| Draw over other apps | Live caption bar and floating button |
| Foreground service + notifications | Keep captions/floating alive in the background |
| Accessibility (optional) | Only to insert dictated text into text fields; without it, text is copied |

## Build from source

Requirements: JDK 17, Android SDK (build-tools 34.0.0, platform android-34), Kotlin 2.x (`kotlinc`).

The speech models and Persian voices live in `app/src/main/assets/`. The native library (`libtinyasr_jni.so`) is a binary and is not committed; build it first:

```bash
# Build the native library (needs Rust + Android NDK; see the script)
./native/build-native.sh
```

Then build the APK:

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export KOTLINC=/path/to/kotlinc/bin/kotlinc   # or kotlinc on PATH
./build-apk.sh
# Output: build/manual/goftar-v1.4.apk (debug-signed)
```

A Gradle project (`settings.gradle.kts` / `app/build.gradle.kts`) is included for Android Studio.

## Version history

- **1.4** — Shenava model, built-in Persian text-to-speech with male and female voices, streaming long-text reading and the history-crash fix.
- **1.3** — SRT export, smart Persian number conversion, searchable history and an About section.
- **1.0** — Live Persian/English dictation, file transcription, live captions over other apps and floating dictation.

See [Releases](../../releases) for the full notes of each version.

## Credits & license

- Shenava model: [Shenava-Rizeh v1.6](https://huggingface.co/Reza2kn/Shenava-Rizeh-v1.6) — GPL-3.0-or-later
- [tinyasr](https://github.com/dkaraush/tinyasr) library and [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) models — Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad) — MIT
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) TTS engine — Apache License 2.0
- Male Piper voice `fa_IR-ganji_adabi-medium` — CC0; female Mimic3 voice `fa-haaniye_low`
- [eSpeak NG](https://github.com/espeak-ng/espeak-ng) phoneme data — GPL-3.0-or-later
- Full details in [NOTICE](NOTICE)

This app's code is released under the [Apache License 2.0](LICENSE). Note: the Shenava model and eSpeak NG data are GPL-3.0-or-later; keep their terms in mind for public distribution.

## Support

⭐ If Goftar is useful to you, support the project with a star on GitHub:
[github.com/raimonred/goftar](https://github.com/raimonred/goftar)

Created by **AmmAR** · GitHub: [raimonred](https://github.com/raimonred) · X: [raimon_red](https://x.com/raimon_red)
