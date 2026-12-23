#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source upstream.lock
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
NDK=${ANDROID_NDK_HOME:-${SDK:?Set ANDROID_HOME}/ndk/28.2.13676358}
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$BIN/aarch64-linux-android26-clang"
[[ -x "$CC" ]] || { echo "Android NDK r28c not found at $NDK" >&2; exit 1; }
mkdir -p .deps
DIR="$PWD/.deps/luajit-android"
if [[ ! -d "$DIR/.git" ]]; then
    git init "$DIR"
    git -C "$DIR" remote add origin https://github.com/LuaJIT/LuaJIT.git
fi
if ! git -C "$DIR" cat-file -e "$LUAJIT_COMMIT^{commit}" 2>/dev/null; then
    git -C "$DIR" fetch --depth 1 origin "$LUAJIT_COMMIT"
fi
git -C "$DIR" checkout --detach "$LUAJIT_COMMIT"
make -C "$DIR" clean
make -C "$DIR" -j"$(nproc)" BUILDMODE=static HOST_CC=gcc \
  CROSS="$BIN/aarch64-linux-android-" STATIC_CC="$CC -fPIC" \
  DYNAMIC_CC="$CC -fPIC" TARGET_LD="$CC" \
  TARGET_AR="$BIN/llvm-ar rcus" TARGET_STRIP="$BIN/llvm-strip" \
  TARGET_SYS=Linux
test -s "$DIR/src/libluajit.a"
