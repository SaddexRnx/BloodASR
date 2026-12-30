#!/bin/sh
# Builds BloodASR for 64-bit Linux and joins it with a model into one file for each language.
#
#   tools/build.sh OUT MODEL...      OUT/bloodasr-<language>-linux-x64 for each <language>.small
#
# The program is built twice: for every computer with AVX2, and for newer ones with AVX-512 VNNI. The first
# one starts, and hands over to the second where it can run.
set -eu
cd "$(dirname "$0")/.."
out=$1
shift
work=$(mktemp -d)
kind=asr/build_kind.blood
trap 'sed -i "s/VNNI: bool = .*/VNNI: bool = true/" $kind; rm -rf "$work"' EXIT
sed -i 's/VNNI: bool = .*/VNNI: bool = false/' $kind
BLOOD_CPU=x86-64-v3 blood build asr.main -o "$work/plain" --opt 3
sed -i 's/VNNI: bool = .*/VNNI: bool = true/' $kind
BLOOD_CPU=icelake-server blood build asr.main -o "$work/faster" --opt 3
mkdir -p "$out"
python3 tools/join.py "$work/plain" "$work/faster" "$out" "$@"
