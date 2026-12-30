<p align="center"><a href="https://bloodasr.sdxrnx.xyz"><img src="docs/banner.png" alt="BloodASR: speech to text in 11 MB of memory" width="100%"></a></p>

<p align="center"><b>Speech to text that runs on your own computer, in 23 languages. Written in <a href="https://github.com/anomalyco/blood">Blood</a>.</b></p>

<p align="center"><a href="https://bloodasr.sdxrnx.xyz">Website</a> &nbsp; <a href="https://github.com/SaddexRnx/BloodASR/releases/latest">Download</a> &nbsp; <a href="#results">Results</a> &nbsp; <a href="#how-it-works">How it works</a></p>

BloodASR is one file of about 32 MB, with the program and a language inside. It needs no internet, no account and no
graphics card. Speak and the words appear, or drop in a recording or a video and get its text and subtitles.

[![BloodASR writing while somebody speaks](docs/demo.jpg)](https://bloodasr.sdxrnx.xyz)

*[Watch the recording](https://bloodasr.sdxrnx.xyz): the real program at real speed.*

## Get started

You need 64-bit Linux and a processor with AVX2 (most since about 2015). Pick the file for
[your language](#languages); this one is for English:

```sh
curl -LO https://github.com/SaddexRnx/BloodASR/releases/latest/download/bloodasr-en-linux-x64
chmod +x bloodasr-en-linux-x64
./bloodasr-en-linux-x64
```

Then open the address it shows, `http://127.0.0.1:7710`. Your sound goes from the browser to the program on the same
computer and nowhere else.

It works without the page too, for WAV files with 16 kHz, one channel and 16 bits:

```sh
./bloodasr-en-linux-x64 talk.wav              # the text
./bloodasr-en-linux-x64 --srt talk.wav        # subtitles
ffmpeg -i film.mp4 -ar 16000 -ac 1 film.wav   # makes such a WAV out of anything
```

## Results

The same recordings on the same computer (2 cores, AVX-512 VNNI), from start to text.

| | TinyASR (Rust) | blood-stt | **BloodASR** |
|---|--:|--:|--:|
| Memory, 12 s of Arabic | 103 MB | 115 MB | **11 MB** |
| Memory, 5 min of Arabic | 159 MB | 215 MB | **31 MB** |
| Time, 12 s of Arabic | 0.77 s | 0.29 s | **0.27 s** |
| Time, 5 min of Arabic | 13.4 s | **4.4 s** | 4.5 s |
| Memory, 5 min of English | 136 MB | 192 MB | **28 MB** |
| Time, 5 min of English | 9.0 s | 5.1 s | **4.5 s** |

[blood-stt](https://github.com/forktheseguys/blood-stt) is another speech program in Blood. It is about as fast, runs
five kinds of models and knows more languages. BloodASR is the one that needs little memory. On a processor without
AVX-512 VNNI it takes about twice as long.

Every number is in [`bench/results`](bench/results), and [`bench/race.py`](bench/race.py) is how they were made.

### Languages

Words wrong in 100, on recordings from Google's FLEURS. The model is the same in both, so the results are close.

| Language | File | TinyASR | BloodASR | | Language | File | TinyASR | BloodASR |
|---|---|--:|--:|---|---|---|--:|--:|
| Arabic | `ar` | 5.8 | 5.8 | | Marathi | `mr` | 19.5 | 19.7 |
| Azerbaijani | `az` | 9.6 | 8.9 | | Persian | `fa` | 9.3 | 9.1 |
| Chinese | `zh` | 9.6 | 9.6 | | Polish | `pl` | 8.1 | 8.2 |
| Czech | `cs` | 8.8 | 8.9 | | Portuguese | `pt` | 6.9 | 6.9 |
| English | `en` | 8.1 | 7.9 | | Russian | `ru` | 6.8 | 6.1 |
| French | `fr` | 9.4 | 8.8 | | Slovak | `sk` | 5.2 | 5.1 |
| German | `de` | 8.1 | 8.1 | | Spanish | `es` | 5.4 | 4.9 |
| Hindi | `hi` | 12.2 | 12.2 | | Turkish | `tr` | 6.9 | 6.7 |
| Indonesian | `id` | 5.4 | 5.4 | | Ukrainian | `uk` | 7.2 | 7.2 |
| Italian | `it` | 5.0 | 5.0 | | Urdu | `ur` | 14.3 | 14.5 |
| Khmer | `km` | 7.9 | 8.2 | | Uzbek | `uz` | | 9.4 |
| Malay | `ms` | 8.0 | 8.2 | | | | | |

Arabic, English, Hindi and Turkish were tested on all 418 to 743 recordings, the others on 55 to 95 each, so half a
point there means little. Chinese and Khmer are counted in letters.

## How it works

Telegram trained small speech models for its own apps and published them as
[TinyASR](https://github.com/dkaraush/tinyasr). BloodASR runs those models with an engine written from the ground up.

- **The model stays on the disk.** Each step reads the weights it needs, 1 MB at most, uses them and lets
  them go. They come from the system's file cache, so this costs about 3 % of the time.
- **Nobody listens too far.** The model weighs every moment of the sound against every other one, in a table that
  would be the largest thing in memory. Here each moment hears what is near it, and shares close to zero are not kept.
- **No sentence goes missing.** Where somebody speaks and no word comes out, that stretch is heard a second time.
- **One file.** The model is packed with an entropy coder made for its 4-bit weights. The first start unpacks it once,
  in about half a second, into `~/.cache/bloodasr` (about 37 MB).
- **Two builds inside.** The program picks the faster one if the processor has AVX-512 VNNI.

## What it can't do yet

- Run on Windows or macOS.
- Find out by itself which language is spoken: you choose the file.
- The other languages of TinyASR. They use a second kind of model.
- Tell speakers apart.

It makes mistakes, mostly with names and in noise. Read the text before you rely on it.

## Build it yourself

You need [Blood](https://github.com/anomalyco/blood) 0.0.26, Python with NumPy, and a model pack and `silero_vad.onnx`
from [TinyASR](https://github.com/dkaraush/tinyasr/tree/main/models), both unpacked with `gunzip`.

```sh
blood test
blood build asr.main -o bloodasr --opt 3
python3 tools/convert.py en-ru-uk.tzf silero_vad.onnx en en.asr   # one language out of a pack
./bloodasr squeeze en.asr en.small                                # packed
tools/build.sh out en.small                                       # out/bloodasr-en-linux-x64
```

## Credits

The models are by [Telegram](https://github.com/TelegramMessenger), and the engine follows
[TinyASR](https://github.com/dkaraush/tinyasr) by [dkaraush](https://github.com/dkaraush). Speech is found with
[Silero VAD](https://github.com/snakers4/silero-vad). [Blood](https://github.com/anomalyco/blood) is by
[Anomaly](https://github.com/anomalyco).

BloodASR is not made or endorsed by any of them. [Apache License 2.0](LICENSE), with details in [NOTICE](NOTICE).
