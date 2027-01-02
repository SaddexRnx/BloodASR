#!/bin/sh
# Builds the browser extension from extension/ and the web app's engine.
#
#   tools/build-extension.sh OUT      OUT/bloodasr-chrome.zip for Chrome, Edge, Brave and the like, OUT/bloodasr-firefox.zip
set -eu
cd "$(dirname "$0")/.."
mkdir -p "$1"
out=$(cd "$1" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
for kind in chrome firefox; do
    to=$work/$kind
    cp -r extension "$to"
    cp docs/app/engine.wasm docs/app/languages.js "$to"
    cp docs/logo/logo.svg "$to"
    cp LICENSE NOTICE THIRD-PARTY.md "$to"
    mkdir "$to/fonts"
    cp docs/fonts/onest*.woff2 docs/fonts/LICENSE "$to/fonts"
    # the engine's thread is the web app's, but it is not on the website here
    sed 's#fetch(`/languages/#fetch(`https://bloodasr.sdxrnx.xyz/languages/#' docs/app/worker.js > "$to/worker.js"
    grep -q 'https://bloodasr.sdxrnx.xyz/languages/' "$to/worker.js"
done
# Firefox: a page of its own in the background instead of a hidden one, and nothing that only Chrome has
python3 - "$work/firefox" <<'P'
import json, os, sys
at = sys.argv[1] + "/manifest.json"
m = json.load(open(at))
m["background"] = {"scripts": ["background.js", "sound.js", "engine.js"]}
m["permissions"] = [p for p in m["permissions"] if p not in ("offscreen", "tabCapture")]
del m["minimum_chrome_version"]
m["browser_specific_settings"] = {"gecko": {"id": "bloodasr@sdxrnx.xyz", "strict_min_version": "140.0", "data_collection_permissions": {"required": ["none"]}}, "gecko_android": {"strict_min_version": "142.0"}}
json.dump(m, open(at, "w"), indent=2)
os.remove(sys.argv[1] + "/engine.html")
P
for kind in chrome firefox; do
    rm -f "$out/bloodasr-$kind.zip"
    (cd "$work/$kind" && find . -type f | sort | TZ=UTC xargs zip -q -X "$out/bloodasr-$kind.zip")
done
ls -l "$out"/bloodasr-chrome.zip "$out"/bloodasr-firefox.zip
