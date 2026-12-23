#!/usr/bin/env bash
set -euo pipefail
APK=${1:?Pass APK path}
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT}}
BT="$SDK/build-tools/35.0.0"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
unzip -tq "$APK"
unzip -qp "$APK" lib/arm64-v8a/libpobnative.so > "$TMP/lib.so"
readelf -h "$TMP/lib.so" | grep -q AArch64
python3 - "$TMP/lib.so" <<'PY'
import sys, subprocess
out=subprocess.check_output(['readelf','-lW',sys.argv[1]],text=True)
loads=[s.split() for s in out.splitlines() if s.strip().startswith('LOAD ')]
assert loads and all(int(s[-1],16)>=16384 for s in loads),out
print('PASS: AArch64 ELF LOAD alignment >=16 KiB')
PY
unzip -Z1 "$APK" | grep -qx 'assets/lua/CalcTools.lua'
unzip -Z1 "$APK" | grep -qx 'assets/licenses/LuaJIT.txt'
unzip -Z1 "$APK" | grep -qx 'assets/licenses/PathOfBuilding-PoE2.txt'
unzip -Z1 "$APK" | grep -qx 'assets/licenses/luautf8.txt'
unzip -qp "$APK" assets/engine.zip > "$TMP/engine.zip"
unzip -tq "$TMP/engine.zip"
for entry in src/Launch.lua src/android_adapter.lua src/Modules/Calcs.lua; do
    unzip -Z1 "$TMP/engine.zip" | grep -Fx "$entry" >/dev/null
done
"$BT/aapt2" dump badging "$APK" | grep -E "versionName='0.2.0'"
"$BT/zipalign" -c -P 16 -v 4 "$APK" >/dev/null
"$BT/apksigner" verify --verbose "$APK"
echo "PASS: archive, ABI, asset paths, alignment, debug signature"
