<div align="center">

<a href="https://bloodasr.sdxrnx.xyz"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo/logo-dark.svg"><img src="docs/logo/logo.svg" alt="BloodASR" height="64"></picture></a>

### Speak into any program. Your words are written there, on your own computer

[![Release](https://img.shields.io/github/v/release/SaddexRnx/BloodASR?color=d4142f&label=release)](https://github.com/SaddexRnx/BloodASR/releases/latest)
[![Tests](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml/badge.svg)](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-59636e)](LICENSE)

[Website](https://bloodasr.sdxrnx.xyz) &nbsp;|&nbsp; [Extension](#new-a-browser-extension) &nbsp;|&nbsp; [Web app](https://bloodasr.sdxrnx.xyz/app/) &nbsp;|&nbsp; [Download](#download) &nbsp;|&nbsp; [Benchmarks](#benchmarks) &nbsp;|&nbsp; [How it works](#how-it-works) &nbsp;|&nbsp; [Build](#build-from-source)

<br>

<img src="docs/demo.gif" alt="Somebody holds Ctrl and the Windows key and speaks, and the words are written into a note. Then the app writes down a video." width="860">

</div>

<br>

BloodASR writes down what you say, and what is said in your recordings and videos. There is nothing to install, no account,
and your sound is sent nowhere.

- **In any program.** On Windows, hold **Ctrl + Win** and speak. Let go, and the words are where your cursor is.
- **On Android.** A keyboard that writes what you say, in any app, and an app for voice messages.
- **In your browser.** An extension that types into any text box, and puts live captions on the videos you watch.
- **Any recording.** Drop in a video or a sound file, then copy the text or save it as subtitles. Click a word to hear it.
- **68 languages.** Each one is fetched once, about 30 MB. After that, no internet is needed. With two or more, the app
  finds out by itself which one you speak.
- **Light.** The Windows app takes 10 to 14 MB of memory while it listens on an old, low-resource PC. No graphics card.

It is written from the ground up in [Blood](https://github.com/anomalyco/blood) and runs the speech models that Telegram
published as [TinyASR](https://github.com/dkaraush/tinyasr).

<div align="center"><img src="docs/app.png" alt="The BloodASR window: recordings on the left, the text of a video with its times on the right" width="820"></div>

## New: a browser extension

<div align="center"><img src="docs/extension-captions.webp" alt="A video about atoms with live captions over it" width="49%"> <img src="docs/extension-speak.webp" alt="A message on a web page. A sentence that was spoken is in it, and the next one appears in the bar below" width="49%"></div>

**[For Chrome, Edge, Brave and Opera](https://bloodasr.sdxrnx.xyz/bloodasr-chrome.zip)** &nbsp;|&nbsp; **[For Firefox](https://bloodasr.sdxrnx.xyz/bloodasr-firefox.zip)**

- **Alt + S** types what you say into the text box you are in. Press it again to stop. With no text box, copy the words from
  the bar.
- **Alt + C** writes live captions for what the tab plays, also in full screen. Afterwards the whole text is there, to copy or
  to save as subtitles.
- All 68 languages, each fetched once. The engine runs inside the extension, and no sound is sent anywhere.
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

Chrome for Android takes no extensions; the [Android keyboard](#new-bloodasr-for-android) types in every app, browsers too.
Kiwi Browser can load the Chrome file from its extensions page, but it was not tested there.

It was tested with Chromium and Firefox 162 on Linux. On a slow computer the captions may come late. Some sites, such as
Google Docs, draw their text themselves and may not take the words. In Firefox some videos cannot be heard.

## New: BloodASR for Android

<div align="center"><img src="docs/android/app.webp" alt="Three screens: three languages spoken one after the other, a recording written down, and the list of languages" width="700"></div>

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
shows how to turn on the keyboard. SHA-256 of version 0.5.0:
`0cc95354f156c3823dc5220b995e5ede9f83cf6ab6aca65806b1323b51150f02`

### How to use the keyboard

1. When you type in any app, tap the keyboard icon at the bottom of the screen. If your phone does not show it, hold the
   space bar of your keyboard.
2. Choose **BloodASR**.
3. Press **Speak** and talk. Press **Done** when you finish.
4. Tap the key on the left to get your own keyboard back.

<div align="center"><img src="docs/android/guide.webp" alt="The four steps as pictures, with the place to tap marked in red" width="560"></div>

## New in 0.3

- **It finds your language.** Get two or more languages, press **Automatic** in the settings, and speak any of them. Pause for
  a second or two before you change to another one.
- **Click a word to hear it.** Recordings and videos play from there, and the word being said turns red.
- **Words lock in one by one.** They appear grey while they may still change, then turn solid.
- **Written while you go on speaking.** After a short press of the keys, each sentence is typed as soon as you pause.
- **No "um".** Sounds like "um" and small words said twice by mistake are left out in 12 languages. A switch in the settings
  turns this off.
- **Made for slow computers.** The app uses about half the processor time while it listens, and the text is there sooner after
  you let go.

## Use it in your browser

**[bloodasr.sdxrnx.xyz/app](https://bloodasr.sdxrnx.xyz/app/)** runs on phones, tablets and computers, with nothing to install. The engine is the same one, built
for browsers: it works on your device, and your sound is sent nowhere.

- All 68 languages, and it can find out by itself which one you speak. Each is fetched once and kept on your device.
- Speak, or open a recording, a voice message or a video. Click a word to hear it, correct the text, save subtitles.
- After the first visit it opens without internet. Put it on your home screen; on Android you can then share a voice message
  from another app to it.
- It needs about 10 MB of memory for the engine, besides what the browser takes. It is slower than the Windows app.

<div align="center"><img src="docs/web.webp" alt="BloodASR in a browser: a recording written down, with the word that is playing in red" width="820"></div>

## Download

### Android

**[Download BloodASR.apk](https://bloodasr.sdxrnx.xyz/BloodASR.apk)**, 2 MB. [More about it](#new-bloodasr-for-android)

### Browser extension

**[Chrome, Edge, Brave, Opera](https://bloodasr.sdxrnx.xyz/bloodasr-chrome.zip)** or **[Firefox](https://bloodasr.sdxrnx.xyz/bloodasr-firefox.zip)**, under 1 MB. [How to install it](#new-a-browser-extension)

### Windows

**[Download BloodASR.exe](https://github.com/SaddexRnx/BloodASR/releases/latest/download/BloodASR.exe)**, 3 MB. Start it and choose your language.

- It is made for 64-bit Windows 10 and 11, and tested on Windows 11. Old processors without AVX2 work too.
- Windows warns about it, because it is new and not signed: press **More info**, then **Run anyway**. The code is all here, and
  [`SHA256SUMS`](https://github.com/SaddexRnx/BloodASR/releases/latest/download/SHA256SUMS) lets you check the file.
- Press the keys shortly, and it keeps listening until you press them again. Other keys can be chosen in the settings.
- Closing the window leaves it by the clock. Your texts are kept in `%LOCALAPPDATA%\BloodASR` and nowhere else.
- It cannot write into programs that run as administrator.

### Linux

One file for each language, for 64-bit Linux on a processor with AVX2 (most since about 2015). It opens a page in your browser.
Choose your language:

| Language | | Language | | Language | |
|---|---|---|---|---|---|
| [Arabic](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ar-linux-x64) | العربية | [Indonesian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-id-linux-x64) | Bahasa Indonesia | [Russian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ru-linux-x64) | Русский |
| [Azerbaijani](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-az-linux-x64) | Azərbaycanca | [Italian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-it-linux-x64) | Italiano | [Slovak](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-sk-linux-x64) | Slovenčina |
| [Chinese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-zh-linux-x64) | 中文 | [Khmer](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-km-linux-x64) | ខ្មែរ | [Spanish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-es-linux-x64) | Español |
| [Czech](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-cs-linux-x64) | Čeština | [Malay](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ms-linux-x64) | Bahasa Melayu | [Turkish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-tr-linux-x64) | Türkçe |
| [English](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-en-linux-x64) | English | [Marathi](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-mr-linux-x64) | मराठी | [Ukrainian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-uk-linux-x64) | Українська |
| [French](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-fr-linux-x64) | Français | [Persian](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-fa-linux-x64) | فارسی | [Urdu](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-ur-linux-x64) | اردو |
| [German](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-de-linux-x64) | Deutsch | [Polish](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-pl-linux-x64) | Polski | [Uzbek](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-uz-linux-x64) | Oʻzbekcha |
| [Hindi](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-hi-linux-x64) | हिन्दी | [Portuguese](https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-pt-linux-x64) | Português |  |  |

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

Most memory used by the engine on Linux, for 12 seconds of Arabic:

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/memory-dark.svg"><img src="docs/memory.svg" alt="blood-stt 115 MB, TinyASR 103 MB, BloodASR 11 MB" width="760"></picture>

| | TinyASR (Rust) | [blood-stt](https://github.com/forktheseguys/blood-stt) | BloodASR |
|---|--:|--:|--:|
| 12 s of Arabic | 0.77 s | 0.29 s | **0.27 s** |
| 12 s of English | 0.59 s | **0.27 s** | **0.27 s** |
| 5 min of Arabic | 13.4 s | **4.4 s** | 4.5 s |
| 5 min of English | 9.0 s | 5.1 s | **4.5 s** |
| Memory, 5 min of Arabic | 159 MB | 215 MB | **31 MB** |
| Memory, 5 min of English | 136 MB | 192 MB | **28 MB** |

From start to text, all on the same computer with 2 cores and AVX-512 VNNI. Without AVX-512 VNNI, BloodASR takes about
twice as long. blood-stt runs five kinds of models and knows more languages. The full results are in
[`bench/results`](bench/results), and [`bench/race.py`](bench/race.py) produced them.

The number for the Windows app is what Task Manager showed while the app listened with its window minimized: four readings
from 9.8 to 14.2 MB, taken with version 0.2. With the window open, all memory that Windows sets aside for it was about 28 MB. The two ways of
counting cannot be compared with each other, or with the table above.

<details>
<summary><b>Accuracy in all 68 languages</b></summary>

<br>

Words wrong in 100 on recordings from Google's FLEURS. Lower is better. Both use the same models, so the results are close.

| Language | TinyASR (Rust) | BloodASR |
|---|--:|--:|
| Afrikaans | 19.2 | 17.7 |
| Amharic | 17.9 | 17.9 |
| Arabic | 5.8 | 5.8 |
| Armenian | 7.8 | 7.4 |
| Assamese | 20.6 | 20.4 |
| Azerbaijani | 9.6 | 8.9 |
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
| Norwegian | 12.6 | 10.1 |
| Odia | 22.0 | 21.8 |
| Persian | 9.3 | 9.1 |
| Polish | 8.1 | 8.2 |
| Portuguese | 6.9 | 6.9 |
| Punjabi | 17.1 | 17.8 |
| Romanian | 11.4 | 11.5 |
| Russian | 6.8 | 6.1 |
| Serbian | 5.7 | 5.7 |
| Slovak | 5.2 | 5.1 |
| Slovenian | 12.9 | 13.2 |
| Spanish | 5.4 | 4.9 |
| Swedish | 14.9 | 14.7 |
| Tajik | 11.1 | 11.1 |
| Tamil | 28.6 | 30.4 |
| Telugu | 19.3 | 19.2 |
| Thai | 11.6 | 8.5 |
| Turkish | 6.9 | 6.7 |
| Ukrainian | 7.2 | 7.2 |
| Urdu | 14.3 | 14.5 |
| Uzbek | not measured | 9.4 |
| Vietnamese | 6.2 | 6.1 |

Arabic, English, Hindi and Turkish were tested on all 418 to 743 recordings, the others on 46 to 95 each, so a point
there means little. Chinese, Cantonese, Japanese, Korean, Thai, Lao, Burmese and Khmer are counted in letters.

</details>

## How it works

| | |
|---|---|
| **Two kinds of network** | 23 languages use one called Zipformer, and the 45 that came with version 0.5 use Zapformer. Both are written in Blood here. |
| **The model stays on the disk** | Each step reads the weights it needs, 1 MB at most, uses them and lets them go. This costs about 3 % of the time. |
| **Attention stays near** | Each moment of the sound is compared with what is near it, and shares close to zero are not kept. |
| **No sentence goes missing** | Where somebody speaks and no word comes out, that stretch is heard a second time. |
| **Everything in one file** | An entropy coder made for 4-bit weights packs the model. The first start unpacks it once, in about half a second, into `~/.cache/bloodasr` (37 MB). |
| **Two builds inside** | The program starts the faster one by itself where the processor allows it. |
| **The app draws itself** | No browser and no graphics card: Blood draws the window, and Windows only the letters, in every script. |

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
tools/release.sh out     # gets the models and makes the Linux files for all 68 languages
```

The Windows app is built on Linux too, with clang 18, lld 18, MinGW-w64 and Python with fontTools:

```sh
tools/build-windows.sh out
```

The engine for browsers is made with `tools/build-web.sh docs/app`; Blood only needs `wasm-ld` for it.

The browser extension is made with `tools/build-extension.sh docs`, from [`extension`](extension) and that engine.

The Android app needs Java and Google's Android SDK and NDK; `tools/build-android.sh` says which parts.

The engine is in [`asr`](asr), the app in [`app`](app), the web app in [`web`](web) and [`docs/app`](docs/app), the Android app in [`android`](android), and the little that has to talk to Windows itself, in C, in
[`app/windows`](app/windows).

Found a mistake, or want your language? [Open an issue](https://github.com/SaddexRnx/BloodASR/issues).

## Credits

- [Telegram](https://github.com/TelegramMessenger) trained the models, and [dkaraush](https://github.com/dkaraush) wrote
  [TinyASR](https://github.com/dkaraush/tinyasr), which this engine follows.
- [tinylid](https://github.com/dkaraush/tinyasr), from the same project, tells the languages apart.
- [Silero VAD](https://github.com/snakers4/silero-vad) finds where somebody speaks.
- [Blood](https://github.com/anomalyco/blood) is made by [Anomaly](https://github.com/anomalyco).

None of them made or endorsed BloodASR. It is under the [Apache License 2.0](LICENSE); see [NOTICE](NOTICE) for the details.
