<div align="center">

<a href="https://bloodasr.sdxrnx.xyz"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo/logo-dark.svg"><img src="docs/logo/logo.svg" alt="BloodASR" height="64"></picture></a>

### Speech to text on your own computer, in 11 MB of memory

[![Release](https://img.shields.io/github/v/release/SaddexRnx/BloodASR?color=d4142f&label=release)](https://github.com/SaddexRnx/BloodASR/releases/latest)
[![Tests](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml/badge.svg)](https://github.com/SaddexRnx/BloodASR/actions/workflows/test.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-59636e)](LICENSE)

[Website](https://bloodasr.sdxrnx.xyz) &nbsp;|&nbsp; [Download](#download) &nbsp;|&nbsp; [Benchmarks](#benchmarks) &nbsp;|&nbsp; [How it works](#how-it-works) &nbsp;|&nbsp; [Build](#build-from-source)

<br>

<img src="docs/demo.gif" alt="BloodASR writes the words while somebody speaks" width="860">

</div>

<br>

BloodASR writes down what you say, and what is said in your recordings and videos. It is one file with a language inside.
There is nothing to install, no account, and nothing is sent anywhere.

- **Live.** Words appear while you speak.
- **Any recording.** Drop in a video or a sound file, then copy the text or save it as subtitles.
- **Offline.** Everything happens on your computer, without a graphics card.
- **Small.** About 32 MB to download, 11 MB of memory for a short recording and about 30 MB for a long one.

It is written from the ground up in [Blood](https://github.com/anomalyco/blood) and runs the speech models that Telegram
published as [TinyASR](https://github.com/dkaraush/tinyasr).

## Download

For 64-bit Linux, on a processor with AVX2 (most since about 2015). Choose your language:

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

Open the address it shows, `http://127.0.0.1:7710`, and press **Speak** or drop in a file. Windows and macOS are next.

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

Most memory used for 12 seconds of Arabic:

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

<details>
<summary><b>Accuracy in all 23 languages</b></summary>

<br>

Words wrong in 100 on recordings from Google's FLEURS. Lower is better. Both use the same models, so the results are close.

| Language | TinyASR (Rust) | BloodASR |
|---|--:|--:|
| Arabic | 5.8 | 5.8 |
| Azerbaijani | 9.6 | 8.9 |
| Chinese | 9.6 | 9.6 |
| Czech | 8.8 | 8.9 |
| English | 8.1 | 7.9 |
| French | 9.4 | 8.8 |
| German | 8.1 | 8.1 |
| Hindi | 12.2 | 12.2 |
| Indonesian | 5.4 | 5.4 |
| Italian | 5.0 | 5.0 |
| Khmer | 7.9 | 8.2 |
| Malay | 8.0 | 8.2 |
| Marathi | 19.5 | 19.7 |
| Persian | 9.3 | 9.1 |
| Polish | 8.1 | 8.2 |
| Portuguese | 6.9 | 6.9 |
| Russian | 6.8 | 6.1 |
| Slovak | 5.2 | 5.1 |
| Spanish | 5.4 | 4.9 |
| Turkish | 6.9 | 6.7 |
| Ukrainian | 7.2 | 7.2 |
| Urdu | 14.3 | 14.5 |
| Uzbek | not measured | 9.4 |

Arabic, English, Hindi and Turkish were tested on all 418 to 743 recordings, the others on 55 to 95 each, so half a point
there means little. Chinese and Khmer are counted in letters.

</details>

## How it works

| | |
|---|---|
| **The model stays on the disk** | Each step reads the weights it needs, 1 MB at most, uses them and lets them go. This costs about 3 % of the time. |
| **Attention stays near** | Each moment of the sound is compared with what is near it, and shares close to zero are not kept. |
| **No sentence goes missing** | Where somebody speaks and no word comes out, that stretch is heard a second time. |
| **Everything in one file** | An entropy coder made for 4-bit weights packs the model. The first start unpacks it once, in about half a second, into `~/.cache/bloodasr` (37 MB). |
| **Two builds inside** | The program starts the faster one by itself where the processor allows it. |

## Limits

- It does not find out which language is spoken. You choose the file.
- It does not tell speakers apart.
- It makes mistakes, mostly with names and in noise. Read the text before you rely on it.

## Build from source

You need [Blood](https://github.com/anomalyco/blood) 0.0.26, Python with NumPy, and `curl`.

```sh
blood test               # the unit tests
tools/release.sh out     # gets the models and makes the files for all 23 languages
```

Found a mistake, or want your language? [Open an issue](https://github.com/SaddexRnx/BloodASR/issues).

## Credits

- [Telegram](https://github.com/TelegramMessenger) trained the models, and [dkaraush](https://github.com/dkaraush) wrote
  [TinyASR](https://github.com/dkaraush/tinyasr), which this engine follows.
- [Silero VAD](https://github.com/snakers4/silero-vad) finds where somebody speaks.
- [Blood](https://github.com/anomalyco/blood) is made by [Anomaly](https://github.com/anomalyco).

None of them made or endorsed BloodASR. It is under the [Apache License 2.0](LICENSE); see [NOTICE](NOTICE) for the details.
