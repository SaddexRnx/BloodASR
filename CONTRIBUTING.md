# Helping with BloodASR

## Test your language

This helps most. Many languages were measured only on clear, read speech, and seven were not tested at all: Albanian,
Bashkir, Kurdish (Kurmanji), Norwegian (Nynorsk), Sinhala, Tatar and Turkmen. Speak for a few minutes, then
[tell us how it went](https://github.com/SaddexRnx/BloodASR/issues/new?template=language.yml). You need no programming for it.

## Report a mistake

[Open an issue](https://github.com/SaddexRnx/BloodASR/issues/new?template=mistake.yml) and say what you did, what happened, and
on which device. Issues are public, so please do not attach private recordings.

## Change the code

1. For anything large, open an issue first, so that nobody does the work twice.
2. Install [Blood](https://github.com/anomalyco/blood) 0.0.26. How to build each part is in the [README](README.md#build-from-source).
3. Run `blood check` and `blood test` before you open a pull request.
4. If you change the engine, say what it does to speed, memory and mistakes, and how you measured it.

Your change will be under the [Apache License 2.0](LICENSE), like the rest.
