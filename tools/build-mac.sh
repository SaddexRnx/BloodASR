#!/bin/sh
# Builds BloodASR.app for Macs with an Apple processor, on a Mac.
#
#   tools/build-mac.sh OUT      needs Blood, the command line tools of Xcode, and Python with fonttools and brotli
set -eu
cd "$(dirname "$0")/.."
out=$1
work=$(mktemp -d)
kind=asr/build_kind.blood
trap 'cp "$work/kind" $kind; rm -rf "$work"' EXIT
cp $kind "$work/kind"
# every Apple processor adds four products of bytes at once
sed -i "" "s/VNNI: bool = .*/VNNI: bool = false/; s/ARM: bool = .*/ARM: bool = true/" $kind
min="-mmacosx-version-min=13.0 -arch arm64"
blood build app.main --target aarch64-apple-darwin --emit ir --release -o "$work/app"
# The window needs the first thread, so Blood's main gets another name and a thread of its own.
for f in "$work"/app/*.ll; do sed -i "" "s/@main(/@blood_main(/g" "$f"; done
ls "$work"/app/*.ll | xargs -P "$(sysctl -n hw.ncpu)" -I{} clang -c $min -O3 -mcpu=apple-m1 -ffp-contract=off -Wno-override-module {} -o {}.o
build=$(TZ=UTC git log -1 --date=format-local:%y%m%d%H%M --format=%cd)
for f in window text sound web; do clang -c $min -O2 -fobjc-arc -Wall -DBUILD="${build}u" "app/mac/$f.m" -o "$work/$f.o"; done
app="$out/BloodASR.app/Contents"
rm -rf "$out/BloodASR.app"
mkdir -p "$app/MacOS" "$app/Resources" "$work/app.iconset"
clang $min -Wl,-dead_strip "$work"/app/*.o "$work"/*.o -o "$app/MacOS/BloodASR" -framework Cocoa -framework CoreText -framework QuartzCore \
    -framework AVFoundation -framework CoreMedia -framework AudioToolbox -framework CoreAudio -framework ApplicationServices -framework ServiceManagement
strip "$app/MacOS/BloodASR"
python3 tools/windows_parts.py "$work"
cp "$work/regular.ttf" "$work/bold.ttf" "$app/Resources"
sips -s format icns "$work/app.ico" --out "$app/Resources/app.icns" >/dev/null 2>&1 || true
cp app/mac/Info.plist "$app"
codesign --force --sign - "$out/BloodASR.app"
du -sh "$out/BloodASR.app"
