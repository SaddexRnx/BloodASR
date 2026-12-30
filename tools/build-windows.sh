#!/bin/sh
# Builds BloodASR.exe for 64-bit Windows, under Linux.
#
#   tools/build-windows.sh OUT      needs Blood, clang 18, lld 18, gcc-mingw-w64-x86-64, and Python with fonttools
set -eu
cd "$(dirname "$0")/.."
out=$1
work=$(mktemp -d)
kind=asr/build_kind.blood
trap 'sed -i "s/VNNI: bool = .*/VNNI: bool = true/" $kind; rm -rf "$work"' EXIT
sed -i 's/VNNI: bool = .*/VNNI: bool = false/' $kind
cc="clang-18 -c --target=x86_64-w64-windows-gnu"

BLOOD_CPU=x86-64-v3 blood build app.main --target x86_64-pc-windows-msvc --emit ir --release -o "$work/ir"
ls "$work"/ir/*.ll | xargs -P "$(nproc)" -I{} $cc -O3 -march=x86-64-v3 -ffp-contract=off -Wno-override-module -ffunction-sections -fdata-sections {} -o {}.o
for f in window text sound web; do
    $cc -O2 -std=c17 -DWIN32_LEAN_AND_MEAN -DUNICODE -D_UNICODE -D_WIN32_WINNT=0x0A00 -Wall -Wextra -Wno-missing-field-initializers -Wno-missing-braces \
        -include stdlib.h app/windows/$f.c -o "$work/$f.o"
done
# Two calls that Blood's runtime expects from its own Windows build.
echo 'void blood_restore_abnormal_exit(void) {} void blood_restore_abnormal_exit_async(void) {}' > "$work/runtime.c"
$cc -O2 "$work/runtime.c" -o "$work/runtime.o"

python3 tools/windows_parts.py "$work"
cp app/windows/app.manifest app/windows/app.rc "$work"
(cd "$work" && x86_64-w64-mingw32-windres app.rc app.res.o)

mkdir -p "$out"
clang-18 --target=x86_64-w64-mingw32 --ld-path="$(command -v ld.lld-18 || command -v ld.lld)" -static -Wl,--gc-sections -Wl,-s -Wl,--stack,8388608 -Wl,--subsystem,windows \
    "$work"/ir/*.o "$work"/*.o -o "$out/BloodASR.exe" \
    -lntdll -ladvapi32 -lsynchronization -lbcrypt -lws2_32 -lucrt -luser32 -lgdi32 -lshell32 -lole32 -loleaut32 -lcomdlg32 -ldwmapi -ldwrite \
    -lwinmm -lwinhttp -lpsapi -lmfplat -lmfreadwrite -lmfuuid -luuid
ls -l "$out/BloodASR.exe"
