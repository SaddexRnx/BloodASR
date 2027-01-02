#!/bin/sh
# Builds the Android app.
#
#   tools/build-android.sh OUT      OUT/bloodasr-0.5.0.apk
#
# Needs Blood, Java, and in ANDROID_HOME: platforms/android-35, build-tools/35.0.0 and ndk/27.3.13750724.
# KEY is the file with the key to sign it with and KEY_PASSWORD its password; without them it is signed for
# trying out only. An update has to be signed with the same key as the version before it.
set -eu
cd "$(dirname "$0")/.."
version=0.5.0 number=8
mkdir -p "$1"
out=$(cd "$1" && pwd)
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.3.13750724"
jar=$ANDROID_HOME/platforms/android-35/android.jar tools=$ANDROID_HOME/build-tools/35.0.0
cc=$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin
kind=asr/build_kind.blood
work=$(mktemp -d)
trap 'sed -i "s/VNNI: bool = .*/VNNI: bool = true/; s/ARM: bool = .*/ARM: bool = false/" $kind; rm -rf "$work"' EXIT
sed -i "s/VNNI: bool = .*/VNNI: bool = false/" $kind
mkdir -p "$work/lib/arm64-v8a" "$work/classes"

# the engine, and the little that lets Java call it: once for every phone, and once ("4") for those that add
# four products at once. The app picks one when it starts.
lib=$work/lib/arm64-v8a
for way in "" 4; do
    cpu=-march=armv8-a
    if [ -n "$way" ]; then
        cpu=-march=armv8-a+dotprod
        sed -i "s/ARM: bool = .*/ARM: bool = true/" $kind
    fi
    BLOOD_CPU=$cpu blood build web --target aarch64-linux-android --emit cdylib --release -o "$lib/libengine$way.so" --emit-header "$work/engine.h"
    "$cc/aarch64-linux-android28-clang" -shared -O2 -I "$work" android/glue.c -o "$lib/libbloodasr$way.so" -L "$lib" -lengine$way -Wl,-z,max-page-size=16384 -Wl,-soname,libbloodasr$way.so
done
# without this it would work, but slowly
"$cc/llvm-objdump" -d "$lib/libengine4.so" | grep -qw sdot
"$cc/llvm-strip" "$lib"/*.so

# the screens
"$tools/aapt2" compile --dir android/res -o "$work/res.zip"
"$tools/aapt2" link -I "$jar" --manifest android/AndroidManifest.xml --min-sdk-version 28 --target-sdk-version 35 \
    --version-code $number --version-name $version -A android/assets --java "$work/gen" -o "$work/app.apk" "$work/res.zip"
javac -nowarn -Xlint:-options -source 17 -target 17 -classpath "$jar" -d "$work/classes" android/java/*.java $(find "$work/gen" -name '*.java')
"$tools/d8" --release --min-api 28 --lib "$jar" --output "$work" $(find "$work/classes" -name '*.class')
(cd "$work" && zip -q app.apk classes.dex && zip -q -0 app.apk lib/arm64-v8a/*.so)
"$tools/zipalign" -f -P 16 4 "$work/app.apk" "$work/even.apk"

if [ -z "${KEY:-}" ]; then
    KEY=$work/try.jks KEY_PASSWORD=trying
    keytool -genkeypair -keystore "$KEY" -storepass trying -alias bloodasr -keyalg RSA -keysize 2048 -validity 30 -dname CN=trying 2> /dev/null
fi
export KEY_PASSWORD
"$tools/apksigner" sign --ks "$KEY" --ks-pass env:KEY_PASSWORD --out "$out/bloodasr-$version.apk" "$work/even.apk"
rm -f "$out/bloodasr-$version.apk.idsig"
ls -l "$out/bloodasr-$version.apk"
