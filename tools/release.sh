#!/bin/sh
# Makes every file of a release: gets TinyASR's model packs, takes each language out, and joins it with the program.
#
#   tools/release.sh OUT      needs Blood, Python with NumPy, and curl
#
# tools/languages.txt lists the pack, the language's name in it, and the name of our file.
set -eu
cd "$(dirname "$0")/.."
out=$1
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
from=https://raw.githubusercontent.com/dkaraush/tinyasr/main/models
curl -fsSL --retry 3 "$from/silero_vad.onnx.gz" | gunzip > "$work/vad.onnx"
blood build asr.main -o "$work/bloodasr" --opt 3
sort tools/languages.txt | while read -r pack name file; do
    if [ ! -f "$work/$pack.tzf" ]; then
        rm -f "$work"/*.tzf
        curl -fsSL --retry 3 "$from/$pack.tzf.gz" | gunzip > "$work/$pack.tzf"
    fi
    python3 tools/convert.py "$work/$pack.tzf" "$work/vad.onnx" "$name" "$work/$file.asr"
    "$work/bloodasr" squeeze "$work/$file.asr" "$work/$file.small"
    rm "$work/$file.asr"
done
tools/build.sh "$out" "$work"/*.small
(cd "$out" && sha256sum bloodasr-* > SHA256SUMS)
