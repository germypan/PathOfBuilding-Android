#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source upstream.lock
DIR="$PWD/.deps/pob"
mkdir -p .deps
if [[ ! -d "$DIR/.git" ]]; then
    git init "$DIR"
    git -C "$DIR" remote add origin https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2.git
fi
if ! git -C "$DIR" cat-file -e "$POB_COMMIT^{commit}" 2>/dev/null; then
    git -C "$DIR" fetch --depth 1 --filter=blob:none origin "$POB_COMMIT"
fi
expected=$(git -C "$DIR" rev-parse "$POB_COMMIT:src/Modules/CalcTools.lua")
actual=$(git hash-object app/src/main/assets/lua/CalcTools.lua)
test "$expected" = "$actual" || { echo "CalcTools does not match pinned upstream" >&2; exit 1; }
echo "PASS: exact upstream CalcTools blob $actual"
