#!/bin/sh
# Builds BloodASR.exe for 64-bit Windows, under Linux.
#
#   tools/build-windows.sh OUT      needs Blood, clang 18, lld 18, gcc-mingw-w64-x86-64, and Python with fonttools
set -eu
cd "$(dirname "$0")/.."
out=$1
work=$(mktemp -d)
kind=asr/build_kind.blood
trap 'sed -i "s/VNNI: bool = .*/VNNI: bool = true/; s/FUSED: bool = .*/FUSED: bool = true/" $kind; rm -rf "$work"' EXIT
cc="clang-18 -c --target=x86_64-w64-windows-gnu"

# The whole program, for processors like $2. Its names get the ending _$1, so that both fit into one file.
program() {
    sed -i "s/VNNI: bool = .*/VNNI: bool = false/; s/FUSED: bool = .*/FUSED: bool = $3/" $kind
    BLOOD_CPU=$2 blood build app.main --target x86_64-pc-windows-msvc --emit ir --release -o "$work/$1"
    ls "$work/$1"/*.ll | xargs -P "$(nproc)" -I{} $cc -O3 -march="$2" -ffp-contract=off -Wno-override-module -ffunction-sections -fdata-sections {} -o {}.o
    x86_64-w64-mingw32-nm -g --defined-only "$work/$1"/*.o | awk -v e="_$1" 'NF == 3 { print $3, $3 e }' | sort -u > "$work/$1.names"
    for f in "$work/$1"/*.o; do x86_64-w64-mingw32-objcopy --redefine-syms="$work/$1.names" "$f"; done
}
program new x86-64-v3 true
program old x86-64-v2 false
if x86_64-w64-mingw32-objdump -d --no-show-raw-insn "$work"/old/*.o | grep -qE '[[:space:]](v[a-z0-9]+|andn|bextr|bzhi|mulx|rorx|sarx|shlx|shrx|lzcnt|movbe)[[:space:]]'; then
    echo "The version for old processors holds an instruction they do not have." >&2
    exit 1
fi
# The time of the last change, such as 2612301458: a newer build takes the place of an older one.
build=$(TZ=UTC git log -1 --date=format-local:%y%m%d%H%M --format=%cd)
for f in start window text sound web; do
    $cc -O2 -std=c17 -DWIN32_LEAN_AND_MEAN -DUNICODE -D_UNICODE -D_WIN32_WINNT=0x0A00 -DBUILD="${build}u" -Wall -Wextra -Wno-missing-field-initializers -Wno-missing-braces \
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
    "$work"/new/*.o "$work"/old/*.o "$work"/*.o -o "$out/BloodASR.exe" \
    -lntdll -ladvapi32 -lsynchronization -lbcrypt -lws2_32 -lucrt -luser32 -lgdi32 -lshell32 -lole32 -loleaut32 -lcomdlg32 -ldwmapi -ldwrite \
    -lwinmm -lwinhttp -lpsapi -lmfplat -lmfreadwrite -lmfuuid -luuid
ls -l "$out/BloodASR.exe"
