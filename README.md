<div align="center">

<a href="https://bloodasr.sdxrnx.xyz"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo/logo-dark.svg"><img src="docs/logo/logo.svg" alt="BloodASR" height="64"></picture></a>

### Speak into any program. Your words are written there, on your own computer

[![Release](https://img.shields.io/github/v/release/SaddexRnx/BloodASR?color=d4142f&label=release)](https://github.com/SaddexRnx/BloodASR/releases/latest)
[![Tests](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml/badge.svg)](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-59636e)](LICENSE)

**English** &nbsp;|&nbsp; [العربية](README.ar.md)

[Website](https://bloodasr.sdxrnx.xyz) &nbsp;|&nbsp; [Extension](#the-browser-extension) &nbsp;|&nbsp; [Web app](https://bloodasr.sdxrnx.xyz/app/) &nbsp;|&nbsp; [Download](#download) &nbsp;|&nbsp; [Benchmarks](#benchmarks) &nbsp;|&nbsp; [How it works](#how-it-works) &nbsp;|&nbsp; [Build](#build-from-source)

<a href="https://bloodasr.sdxrnx.xyz/video-en.mp4"><img src="docs/video-en.webp" alt="BloodASR 0.5 in one minute: 75 languages, on Windows, Android, Linux, in the browser and as an extension" width="100%"></a>

[Watch it with sound](https://bloodasr.sdxrnx.xyz/video-en.mp4)

</div>

<br>

BloodASR writes down what you say, and what is said in your recordings and videos. It is free, there is no account,
and your sound is sent nowhere.

- **In any program.** On Windows, hold **Ctrl + Win** and speak; on a Mac, hold **Control + Option**. Let go, and the words
  are where your cursor is.
- **On Android.** A keyboard that writes what you say, in any app, and an app for voice messages.
- **In your browser.** An extension that types into any text box, and puts live captions on the videos you watch.
- **Any recording.** Drop in a video or a sound file, then copy the text or save it as subtitles. Click a word to hear it.
- **75 languages.** Each one is fetched once, about 30 MB. After that, no internet is needed. With two or more, the app
  finds out by itself which one you speak.
- **Light.** The Windows app takes 10 to 14 MB of memory while it listens on an old, low-resource PC. No graphics card.

It is written from the ground up in [Blood](https://github.com/anomalyco/blood) and runs the speech models that Telegram
published as [TinyASR](https://github.com/dkaraush/tinyasr).

## New in 0.6

- **A Mac app**, for Macs with an Apple processor. [Download and first start](#mac)
- **Your words.** Write down names, places and words of your work, and they are heard better. With a list of 155 names from our
  English recordings, 16 of them were missed instead of 30.
- **"Friday, no wait, Thursday" becomes "Thursday".** When you take a word back, only the right one is written. In English,
  Arabic and French.
- **Faster.** The engine takes about 20 % less time, and words show up sooner while you speak.

### Since 0.5

- **52 more languages, 75 in all.** Korean, Japanese, Vietnamese, Serbian, Dutch, Greek, Hebrew, Thai and many more. Tamil,
  Kurdish (Sorani), Hebrew and Odia still get many words wrong, and seven languages are not tested.
  [See every language](#languages)
- **A search box** for languages in the web app and in the browser extension.

<a href="https://bloodasr.sdxrnx.xyz"><picture><source media="(max-width: 600px)" srcset="docs/languages-tall.webp"><img src="docs/languages.webp" alt="More languages, 75 in all: Korean, Serbian, Vietnamese, Japanese and 48 more are new. Drawings of BloodASR on Windows, in the browser, on Android, on Linux and as a web app" width="100%"></picture></a>

## The browser extension

**[For Chrome, Edge, Brave and Opera](https://bloodasr.sdxrnx.xyz/bloodasr-chrome.zip)** &nbsp;|&nbsp; **[For Firefox](https://bloodasr.sdxrnx.xyz/bloodasr-firefox.zip)**

- **Alt + S** types what you say into the text box you are in. Press it again to stop. With no text box, copy the words from
  the bar.
- **Alt + C** writes live captions for what the tab plays, also in full screen. Afterwards the whole text is there, to copy or
  to save as subtitles.
- All 75 languages, each fetched once. The engine runs inside the extension, and no sound is sent anywhere.
- It sees no page until you press the keys or its button, and then only that tab.

### Install it in Chrome, Edge, Brave or Opera

1. Download the file and extract it. Keep the folder, because the browser reads it from there.
2. Open `chrome://extensions` and turn on **Developer mode**.
3. Press **Load unpacked** and choose the folder.

### Install it in Firefox

1. Download the file.
2. Open `about:debugging#/runtime/this-firefox`.
3. Press **Load Temporary Add-on** and choose the file. Firefox removes it when it closes, until Mozilla has signed it.

### On a phone

Chrome for Android takes no extensions; the [Android keyboard](#the-android-app) types in every app, browsers too.
Kiwi Browser can load the Chrome file from its extensions page, but it was not tested there.

It was tested with Chromium and Firefox 162 on Linux. On a slow computer the captions may come late. Some sites, such as
Google Docs, draw their text themselves and may not take the words. In Firefox some videos cannot be heard.

## The Android app

**[Download BloodASR.apk](https://bloodasr.sdxrnx.xyz/BloodASR.apk)**, 2 MB, for Android 9 and newer.

- **A keyboard for your voice.** Press **Speak** in any app. Words that are sure go into the text, the others wait on the
  keyboard until they are.
- **Voice messages as text.** Share one from another app to BloodASR. Tap a word to hear it, correct the text, save subtitles.
- **Several languages in one go.** With two or more languages it notices which one you speak, also when you change without a
  pause. One short word is often too little to tell.
- **On your phone.** It fetches each language once, about 30 MB. After that it needs no internet.
- **Quick on phones since about 2018.** Their processors add four products at once, and on such a processor the engine is over
  four times faster than without. On older phones the words may come late.

Open the file and allow the installation: Android warns about it, because it does not come from the Play Store. Then the app
shows how to turn on the keyboard. SHA-256 of version 0.6.0:
`745196596159264396e2b810ffb8dac397f78ca700550095c28cec8bbe7878c7`

### How to use the keyboard

1. When you type in any app, tap the keyboard icon at the bottom of the screen. If your phone does not show it, hold the
   space bar of your keyboard.
2. Choose **BloodASR**.
3. Press **Speak** and talk. Press **Done** when you finish.
4. Tap the key on the left to get your own keyboard back.

[The same steps with pictures](https://bloodasr.sdxrnx.xyz/#keyboard)

## More it can do

- **It finds your language.** Get two or more languages, press **Automatic** in the settings, and speak any of them. Pause for
  a second or two before you change to another one.
- **Click a word to hear it.** Recordings and videos play from there, and the word being said turns red.
- **Words lock in one by one.** They appear grey while they may still change, then turn solid.
- **Written while you go on speaking.** After a short press of the keys, each sentence is typed as soon as you pause.
- **Your words.** In the settings, write names and words of your work, one in each line, up to 500. They are written the way you
  wrote them. Short, common words do not belong there: they would show up too often.
- **No "um".** Sounds like "um" and small words said twice by mistake are left out in 12 languages. A switch in the settings
  turns this off.
- **Made for slow computers.** The app uses about half the processor time while it listens, and the text is there sooner after
  you let go.

## Use it in your browser

**[bloodasr.sdxrnx.xyz/app](https://bloodasr.sdxrnx.xyz/app/)** runs on phones, tablets and computers, with nothing to install. The engine is the same one, built
for browsers: it works on your device, and your sound is sent nowhere.

- All 75 languages, and it can find out by itself which one you speak. Each is fetched once and kept on your device.
- Speak, or open a recording, a voice message or a video. Click a word to hear it, correct the text, save subtitles.
- After the first visit it opens without internet. Put it on your home screen; on Android you can then share a voice message
  from another app to it.
- It needs about 10 MB of memory for the engine, besides what the browser takes. It is slower than the Windows app.

## Download

### Mac

**[Download BloodASR-mac.zip](https://bloodasr.sdxrnx.xyz/BloodASR-mac.zip)**, under 1 MB, for Macs with an Apple processor (M1 and newer) and macOS 13 or newer.

1. Open the file and move BloodASR to your Applications.
2. Start it. The Mac stops it the first time, because it is not signed by Apple.
3. Open **System Settings**, then **Privacy & Security**, and press **Open Anyway**.
4. Say yes to the microphone, and to **Accessibility**: without that it cannot write into other programs.

Then hold **Control + Option** and speak. It was tested on macOS 26, with recordings played into it. Older ones, and a real
microphone, were not tested: [tell us](https://github.com/SaddexRnx/BloodASR/issues/new/choose) how it goes.

### Android

**[Download BloodASR.apk](https://bloodasr.sdxrnx.xyz/BloodASR.apk)**, 2 MB. [More about it](#the-android-app)

### Browser extension

**[Chrome, Edge, Brave, Opera](https://bloodasr.sdxrnx.xyz/bloodasr-chrome.zip)** or **[Firefox](https://bloodasr.sdxrnx.xyz/bloodasr-firefox.zip)**, under 1 MB. [How to install it](#the-browser-extension)

### Windows

**[Download BloodASR.exe](https://github.com/SaddexRnx/BloodASR/releases/latest/download/BloodASR.exe)**, 4 MB. Start it and choose your language.

- It is made for 64-bit Windows 10 and 11, and tested on Windows 11. Old processors without AVX2 work too.
- Windows warns about it, because it is new and not signed: press **More info**, then **Run anyway**. The code is all here, and
  [`SHA256SUMS`](https://github.com/SaddexRnx/BloodASR/releases/latest/download/SHA256SUMS) lets you check the file.
- Press the keys shortly, and it keeps listening until you press them again. Other keys can be chosen in the settings.
- Closing the window leaves it by the clock. Your texts are kept in `%LOCALAPPDATA%\BloodASR` and nowhere else.
- It cannot write into programs that run as administrator.

### Linux

One file for each language, for 64-bit Linux on a processor with AVX2 (most since about 2015). It opens a page in your browser.
Choose your language:

<details>
<summary><b>All 75 languages</b></summary>

<br>

| Language | | Language | | Language | |
|---|---|---|---|---|---|
| [Afrikaans](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-af-linux-x64) | Afrikaans | [Greek](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-el-linux-x64) | Ελληνικά | [Norwegian (Nynorsk)](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-nn-linux-x64) | Norsk nynorsk |
| [Albanian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sq-linux-x64) | Shqip | [Gujarati](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-gu-linux-x64) | ગુજરાતી | [Odia](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-or-linux-x64) | ଓଡ଼ିଆ |
| [Amharic](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-am-linux-x64) | አማርኛ | [Hebrew](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-he-linux-x64) | עברית | [Persian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-fa-linux-x64) | فارسی |
| [Arabic](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ar-linux-x64) | العربية | [Hindi](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-hi-linux-x64) | हिन्दी | [Polish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-pl-linux-x64) | Polski |
| [Armenian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-hy-linux-x64) | Հայերեն | [Hungarian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-hu-linux-x64) | Magyar | [Portuguese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-pt-linux-x64) | Português |
| [Assamese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-as-linux-x64) | অসমীয়া | [Icelandic](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-is-linux-x64) | Íslenska | [Punjabi](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-pa-linux-x64) | ਪੰਜਾਬੀ |
| [Azerbaijani](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-az-linux-x64) | Azərbaycanca | [Indonesian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-id-linux-x64) | Bahasa Indonesia | [Romanian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ro-linux-x64) | Română |
| [Bashkir](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ba-linux-x64) | Башҡортса | [Italian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-it-linux-x64) | Italiano | [Russian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ru-linux-x64) | Русский |
| [Belarusian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-be-linux-x64) | Беларуская | [Japanese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ja-linux-x64) | 日本語 | [Serbian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sr-linux-x64) | Српски |
| [Bengali](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-bn-linux-x64) | বাংলা | [Kannada](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-kn-linux-x64) | ಕನ್ನಡ | [Sinhala](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-si-linux-x64) | සිංහල |
| [Bosnian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-bs-linux-x64) | Bosanski | [Kazakh](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-kk-linux-x64) | Қазақша | [Slovak](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sk-linux-x64) | Slovenčina |
| [Bulgarian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-bg-linux-x64) | Български | [Khmer](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-km-linux-x64) | ខ្មែរ | [Slovenian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sl-linux-x64) | Slovenščina |
| [Burmese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-my-linux-x64) | မြန်မာ | [Korean](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ko-linux-x64) | 한국어 | [Spanish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-es-linux-x64) | Español |
| [Cantonese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-yue-linux-x64) | 粵語 | [Kurdish (Kurmanji)](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-kmr-linux-x64) | Kurdî (Kurmancî) | [Swedish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sv-linux-x64) | Svenska |
| [Chinese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-zh-linux-x64) | 中文 | [Kurdish (Sorani)](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ckb-linux-x64) | کوردیی ناوەندی | [Tajik](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-tg-linux-x64) | Тоҷикӣ |
| [Croatian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-hr-linux-x64) | Hrvatski | [Kyrgyz](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ky-linux-x64) | Кыргызча | [Tamil](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ta-linux-x64) | தமிழ் |
| [Czech](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-cs-linux-x64) | Čeština | [Lao](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-lo-linux-x64) | ລາວ | [Tatar](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-tt-linux-x64) | Татарча |
| [Danish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-da-linux-x64) | Dansk | [Latvian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-lv-linux-x64) | Latviešu | [Telugu](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-te-linux-x64) | తెలుగు |
| [Dutch](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-nl-linux-x64) | Nederlands | [Lithuanian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-lt-linux-x64) | Lietuvių | [Thai](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-th-linux-x64) | ไทย |
| [English](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-en-linux-x64) | English | [Macedonian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-mk-linux-x64) | Македонски | [Turkish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-tr-linux-x64) | Türkçe |
| [Estonian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-et-linux-x64) | Eesti | [Malay](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ms-linux-x64) | Bahasa Melayu | [Turkmen](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-tk-linux-x64) | Türkmençe |
| [Finnish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-fi-linux-x64) | Suomi | [Malayalam](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ml-linux-x64) | മലയാളം | [Ukrainian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-uk-linux-x64) | Українська |
| [French](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-fr-linux-x64) | Français | [Marathi](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-mr-linux-x64) | मराठी | [Urdu](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ur-linux-x64) | اردو |
| [Georgian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ka-linux-x64) | ქართული | [Mongolian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-mn-linux-x64) | Монгол | [Uzbek](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-uz-linux-x64) | Oʻzbekcha |
| [German](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-de-linux-x64) | Deutsch | [Norwegian (Bokmål)](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-no-linux-x64) | Norsk bokmål | [Vietnamese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-vi-linux-x64) | Tiếng Việt |

</details>

Then make the file executable and start it. For English:

```sh
chmod +x bloodasr-en-linux-x64
./bloodasr-en-linux-x64
```

Open the address it shows, `http://127.0.0.1:7710`, and press **Speak** or drop in a file.

<details>
<summary><b>Use it from the command line</b></summary>

<br>

It reads WAV files with 16 kHz, one channel and 16 bits. `ffmpeg` makes one out of anything:

```sh
ffmpeg -i film.mp4 -ar 16000 -ac 1 film.wav
./bloodasr-en-linux-x64 film.wav              # the text
./bloodasr-en-linux-x64 --srt film.wav        # subtitles
```

</details>

## Benchmarks

<div align="center"><a href="docs/benchmarks.webp"><img src="docs/benchmarks.webp" alt="One hour of English: BloodASR 25.8 s and 47 MB. Memory for 12 seconds: BloodASR 12 MB, TinyASR 77 MB, the others 98 to 961 MB. Words wrong in 100: BloodASR 8.1 in English and 6.3 in Arabic" width="100%"></a></div>

Seventeen engines and builds on the same computer, with 4 cores each. BloodASR took the least memory. One engine was faster,
and some with larger models got fewer words wrong in English. All numbers and how they were measured:
[`bench/results/engines.txt`](bench/results/engines.txt).

An earlier test on a smaller computer:

| | TinyASR (Rust) | [blood-stt](https://github.com/forktheseguys/blood-stt) | BloodASR |
|---|--:|--:|--:|
| 12 s of Arabic | 0.77 s | 0.29 s | **0.27 s** |
| 12 s of English | 0.59 s | **0.27 s** | **0.27 s** |
| 5 min of Arabic | 13.4 s | **4.4 s** | 4.5 s |
| 5 min of English | 9.0 s | 5.1 s | **4.5 s** |
| Memory, 5 min of Arabic | 159 MB | 215 MB | **31 MB** |
| Memory, 5 min of English | 136 MB | 192 MB | **28 MB** |

From start to text, all on the same computer with 2 cores and AVX-512 VNNI. Without AVX-512 VNNI, BloodASR takes about
twice as long. All this was measured with versions before 0.6, which is faster. blood-stt runs five kinds of models and knows more languages. The full results are in
[`bench/results`](bench/results), and [`bench/race.py`](bench/race.py) produced them.

The number for the Windows app is what Task Manager showed while the app listened with its window minimized: four readings
from 9.8 to 14.2 MB, taken with version 0.2. With the window open, all memory that Windows sets aside for it was about 28 MB. The two ways of
counting cannot be compared with each other, or with the table above.

## Languages

All 75, and how many words each gets wrong.

<details>
<summary><b>Accuracy in all 75 languages</b></summary>

<br>

Words wrong in 100 on recordings from Google's FLEURS. Lower is better. Both use the same models, so the results are close.

| Language | TinyASR (Rust) | BloodASR |
|---|--:|--:|
| Afrikaans | 19.2 | 17.7 |
| Albanian | not tested | not tested |
| Amharic | 17.9 | 17.9 |
| Arabic | 5.8 | 5.8 |
| Armenian | 7.8 | 7.4 |
| Assamese | 20.6 | 20.4 |
| Azerbaijani | 9.6 | 8.9 |
| Bashkir | not tested | not tested |
| Belarusian | 12.9 | 10.5 |
| Bengali | 13.2 | 13.4 |
| Bosnian | 7.6 | 7.1 |
| Bulgarian | 8.1 | 8.2 |
| Burmese | 6.1 | 6.2 |
| Cantonese | 11.9 | 10.8 |
| Chinese | 9.6 | 9.6 |
| Croatian | 8.3 | 8.1 |
| Czech | 8.8 | 8.9 |
| Danish | 16.8 | 15.0 |
| Dutch | 12.6 | 12.4 |
| English | 8.1 | 7.9 |
| Estonian | 11.3 | 11.3 |
| Finnish | 8.6 | 8.3 |
| French | 9.4 | 8.8 |
| Georgian | 13.9 | 13.5 |
| German | 8.1 | 8.1 |
| Greek | 10.7 | 10.7 |
| Gujarati | 18.8 | 18.8 |
| Hebrew | 21.9 | 22.1 |
| Hindi | 12.2 | 12.2 |
| Hungarian | 13.2 | 13.3 |
| Icelandic | 10.7 | 10.2 |
| Indonesian | 5.4 | 5.4 |
| Italian | 5.0 | 5.0 |
| Japanese | 7.3 | 7.3 |
| Kannada | 16.6 | 16.1 |
| Kazakh | 9.8 | 8.6 |
| Khmer | 7.9 | 8.2 |
| Korean | 4.8 | 4.8 |
| Kurdish (Kurmanji) | not tested | not tested |
| Kurdish (Sorani) | 30.7 | 30.7 |
| Kyrgyz | 11.0 | 10.8 |
| Lao | 13.0 | 11.3 |
| Latvian | 6.0 | 6.1 |
| Lithuanian | 10.2 | 10.4 |
| Macedonian | 6.7 | 6.7 |
| Malay | 8.0 | 8.2 |
| Malayalam | 16.9 | 17.0 |
| Marathi | 19.5 | 19.7 |
| Mongolian | 13.5 | 12.4 |
| Norwegian (Bokmål) | 12.6 | 10.1 |
| Norwegian (Nynorsk) | not tested | not tested |
| Odia | 22.0 | 21.8 |
| Persian | 9.3 | 9.1 |
| Polish | 8.1 | 8.2 |
| Portuguese | 6.9 | 6.9 |
| Punjabi | 17.1 | 17.8 |
| Romanian | 11.4 | 11.5 |
| Russian | 6.8 | 6.1 |
| Serbian | 5.7 | 5.7 |
| Sinhala | not tested | not tested |
| Slovak | 5.2 | 5.1 |
| Slovenian | 12.9 | 13.2 |
| Spanish | 5.4 | 4.9 |
| Swedish | 14.9 | 14.7 |
| Tajik | 11.1 | 11.1 |
| Tamil | 28.6 | 30.4 |
| Tatar | not tested | not tested |
| Telugu | 19.3 | 19.2 |
| Thai | 11.6 | 8.5 |
| Turkish | 6.9 | 6.7 |
| Turkmen | not tested | not tested |
| Ukrainian | 7.2 | 7.2 |
| Urdu | 14.3 | 14.5 |
| Uzbek | not measured | 9.4 |
| Vietnamese | 6.2 | 6.1 |

Arabic, English, Hindi and Turkish were tested on all 418 to 743 recordings, the others on 46 to 95 each, so a point
there means little. Chinese, Cantonese, Japanese, Korean, Thai, Lao, Burmese and Khmer are counted in letters.

**Not tested:** Albanian, Bashkir, Kurdish (Kurmanji), Norwegian (Nynorsk), Sinhala, Tatar and Turkmen. We had no test
recordings of them, so how many words they get wrong here is not known. We only checked on 12 recordings in other
languages that BloodASR writes about the same as TinyASR. TinyASR itself reports, on Common Voice: Albanian 12.8,
Bashkir 6.3, Kurmanji 11.5, Nynorsk 27.2, Tatar 6.5 and Turkmen 14.9. It has no number for Sinhala.

</details>

## How it works

| | |
|---|---|
| **Two kinds of network** | 23 languages use one called Zipformer, and the 52 that came with version 0.5 use Zapformer. Both are written in Blood here. |
| **The model stays on the disk** | Each step reads the weights it needs, 1 MB at most, uses them and lets them go. This costs about 3 % of the time. |
| **Attention stays near** | Each moment of the sound is compared with what is near it, and shares close to zero are not kept. |
| **No sentence goes missing** | Where somebody speaks and no word comes out, that stretch is heard a second time. |
| **Your words help the search** | While the engine looks for the best sentence, one that goes along with a word of yours gets a little help, letter by letter. If the word is not finished, the help is taken back. |
| **Everything in one file** | An entropy coder made for 4-bit weights packs the model. The first start unpacks it once, in about half a second, into `~/.cache/bloodasr` (37 MB). |
| **Two builds inside** | The program starts the faster one by itself where the processor allows it. |
| **The app draws itself** | No browser and no graphics card: Blood draws the window, and Windows or macOS only the letters, in every script. |

## Limits

- Which language is spoken is found out on Windows, on Android and in the browser, among those you have. A word or two may be too little to tell.
- On Windows and in the browser, what you say into the microphone is not kept as sound. The Android app keeps it on the phone
  until you delete the text or the phone needs the room.
- It was measured with clear, read speech. How well it does with dialects, such as spoken Arabic, was not measured.
- It does not tell speakers apart.
- It makes mistakes, mostly with names and in noise. Read the text before you rely on it.

## Build from source

You need [Blood](https://github.com/anomalyco/blood) 0.0.26, Python with NumPy, and `curl`.

```sh
blood test               # the unit tests
tools/release.sh out     # gets the models and makes the Linux files for all 75 languages
```

The Windows app is built on Linux too, with clang 18, lld 18, MinGW-w64 and Python with fontTools:

```sh
tools/build-windows.sh out
```

The Mac app is built on a Mac, with `tools/build-mac.sh out`.

The engine for browsers is made with `tools/build-web.sh docs/app`; Blood only needs `wasm-ld` for it.

The browser extension is made with `tools/build-extension.sh docs`, from [`extension`](extension) and that engine.

The Android app needs Java and Google's Android SDK and NDK; `tools/build-android.sh` says which parts.

The engine is in [`asr`](asr), the app in [`app`](app), the web app in [`web`](web) and [`docs/app`](docs/app), the Android app in [`android`](android), and the little that has to talk to Windows itself, in C, in
[`app/windows`](app/windows), and to macOS in [`app/mac`](app/mac).

Found a mistake, or want to help? [CONTRIBUTING.md](CONTRIBUTING.md) says how. Testing your own language helps most.

## Credits

- [Telegram](https://github.com/TelegramMessenger) trained the models, and [dkaraush](https://github.com/dkaraush) wrote
  [TinyASR](https://github.com/dkaraush/tinyasr), which this engine follows.
- [tinylid](https://github.com/dkaraush/tinyasr), from the same project, tells the languages apart.
- [Silero VAD](https://github.com/snakers4/silero-vad) finds where somebody speaks.
- [MIC](https://github.com/anartz/mic) by anartz showed the way on the Mac.
- [Blood](https://github.com/anomalyco/blood) is made by [Anomaly](https://github.com/anomalyco).

None of them made or endorsed BloodASR. It is under the [Apache License 2.0](LICENSE); see [NOTICE](NOTICE) for the details.
