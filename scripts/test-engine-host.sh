#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
LUA="${HOST_LUAJIT_DIR:-$PWD/.deps/luajit-host}/src"
test -s "$LUA/libluajit.a"
mkdir -p .deps/host-test
gcc -O2 -I"$LUA" -c .deps/luautf8/lutf8lib.c -o .deps/host-test/utf8.o
g++ -std=c++17 -O2 -I"$LUA" -Iapp/src/main/cpp tests/engine_cli.cpp app/src/main/cpp/engine.cpp .deps/host-test/utf8.o "$LUA/libluajit.a" -Wl,-E -ldl -lm -lz -o .deps/host-test/engine
python3 tests/test_engine.py "$PWD/.deps/host-test/engine"

python3 tests/test_parity.py "$PWD/.deps/host-test/engine" "$PWD/app/src/main/assets/engine.zip"
