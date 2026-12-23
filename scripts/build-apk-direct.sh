#!/usr/bin/env bash
# Alternate local build using the exact same Java/JNI sources, without Maven/Gradle.
set -euo pipefail
cd "$(dirname "$0")/.."
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT}}
NDK=${ANDROID_NDK_HOME:-$SDK/ndk/28.2.13676358}
BT="$SDK/build-tools/35.0.0"
CMAKE="$SDK/cmake/3.22.1/bin"
JAR="$SDK/platforms/android-35/android.jar"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
OUT="${1:-$PWD/app/build/direct/PoB2-Android-Lab-0.2.1-arm64-debug.apk}"
mkdir -p "$(dirname "$OUT")"
OUT=$(realpath -m "$OUT")
"$CMAKE/cmake" -S app/src/main/cpp -B "$TMP/native" -G Ninja \
  -DCMAKE_MAKE_PROGRAM="$CMAKE/ninja" \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release
"$CMAKE/cmake" --build "$TMP/native" -j2
# AGP normally supplies the application package, SDK and version fields.
sed 's/<manifest /<manifest package="it.germypan.pobandroid" /;s/<application /<application android:debuggable="true" android:extractNativeLibs="false" /' \
   app/src/main/AndroidManifest.xml > "$TMP/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$TMP/resources.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$TMP/AndroidManifest.xml" \
  --min-sdk-version 26 --target-sdk-version 35 --version-code 22 --version-name 0.2.1 \
  -A app/src/main/assets --auto-add-overlay -R "$TMP/resources.zip" -o "$TMP/unsigned.apk"
mkdir -p "$TMP/classes" "$TMP/dex"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$JAR" -d "$TMP/classes" \
  $(find app/src/main/java -name '*.java')
"$BT/d8" --min-api 26 --lib "$JAR" --output "$TMP/dex" \
  $(find "$TMP/classes" -name '*.class')
python3 - "$TMP" <<'PY'
import pathlib,sys,zipfile
p=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(p/'unsigned.apk','a') as z:
    for dex in sorted((p/'dex').glob('*.dex')):
        z.write(dex,dex.name,compress_type=zipfile.ZIP_DEFLATED)
    z.write(p/'native/libpobnative.so','lib/arm64-v8a/libpobnative.so',compress_type=zipfile.ZIP_STORED)
PY
"$BT/zipalign" -P 16 -f 4 "$TMP/unsigned.apk" "$TMP/aligned.apk"
KEY="${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
if [[ ! -f "$KEY" ]]; then
    mkdir -p "$(dirname "$KEY")"
    keytool -genkeypair -keystore "$KEY" -storepass android -keypass android \
      -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
      -dname 'CN=Android Debug,O=Android,C=US'
fi
"$BT/apksigner" sign --ks "$KEY" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$OUT" "$TMP/aligned.apk"
scripts/check-apk.sh "$OUT"
