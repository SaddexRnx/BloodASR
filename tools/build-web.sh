#!/bin/sh
# Builds the engine for browsers.
#
#   tools/build-web.sh OUT      OUT/engine.wasm; needs Blood and lld
set -eu
cd "$(dirname "$0")/.."
mkdir -p "$1"
out=$(cd "$1" && pwd)
kind=asr/build_kind.blood
work=$(mktemp -d)
trap 'sed -i "s/VNNI: bool = .*/VNNI: bool = true/; s/FUSED: bool = .*/FUSED: bool = true/" $kind; rm -rf "$work"' EXIT
sed -i "s/VNNI: bool = .*/VNNI: bool = false/; s/FUSED: bool = .*/FUSED: bool = false/" $kind
# Reading and writing files is left open: the page does it (docs/app/worker.js).
printf '#!/bin/sh\nexec %s --allow-undefined "$@"\n' "$(command -v wasm-ld-18 || command -v wasm-ld)" > "$work/ld"
chmod +x "$work/ld"
BLOOD_WASM_LD="$work/ld" blood build web --target wasm32-unknown-unknown --emit cdylib --release -o "$out/engine.wasm"
ls -l "$out/engine.wasm"
