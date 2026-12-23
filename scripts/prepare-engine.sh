#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source upstream.lock
mkdir -p .deps
POB="${POB_SOURCE_DIR:-$PWD/.deps/pob-engine}"
UTF="$PWD/.deps/luautf8"
if [[ ! -d "$POB/.git" ]]; then
    git init "$POB"
    git -C "$POB" remote add origin https://github.com/PathOfBuildingCommunity/PathOfBuilding-PoE2.git
    git -C "$POB" config remote.origin.promisor true
    git -C "$POB" config remote.origin.partialclonefilter blob:none
    git -C "$POB" fetch --filter=blob:none --depth 1 origin "$POB_COMMIT"
    git -C "$POB" sparse-checkout set --no-cone '/src/*.lua' '/src/Classes/' '/src/Modules/' '/src/Data/' '!/src/Data/**/*.zst' '/src/TreeData/**/tree.lua' '/src/TreeData/legion/tree-legion.lua' '/runtime/lua/' '/manifest.xml' '/LICENSE.md'
    git -C "$POB" checkout --detach "$POB_COMMIT"
fi
test "$(git -C "$POB" rev-parse HEAD)" = "$POB_COMMIT"
if [[ ! -d "$UTF/.git" ]]; then
    git init "$UTF"
    git -C "$UTF" remote add origin https://github.com/starwing/luautf8.git
    git -C "$UTF" fetch --depth 1 origin "$LUAUTF8_COMMIT"
    git -C "$UTF" checkout --detach "$LUAUTF8_COMMIT"
fi
test "$(git -C "$UTF" rev-parse HEAD)" = "$LUAUTF8_COMMIT"
cp "$UTF/LICENSE" app/src/main/assets/licenses/luautf8.txt
python3 - "$POB" <<'PY'
import pathlib, subprocess, zipfile, sys, hashlib
root=pathlib.Path(sys.argv[1])
files=subprocess.check_output(['git','-C',str(root),'ls-files','-z']).decode().split('\0')
def allowed(name):
 p=pathlib.PurePosixPath(name)
 if name in ('manifest.xml','LICENSE.md'):return True
 if p.suffix!='.lua':return False
 if name.startswith('runtime/lua/'):return True
 if name.startswith('src/'):
  return len(p.parts)==2 or p.parts[1] in ('Classes','Modules','Data','TreeData')
 return False
chosen=sorted(n for n in files if allowed(n))
assert len(chosen)>1000,len(chosen)
path=pathlib.Path('app/src/main/assets/engine.zip')
with zipfile.ZipFile(path,'w',zipfile.ZIP_DEFLATED,compresslevel=5) as z:
 for name in chosen:
  if not (root/name).is_file():raise RuntimeError('missing selected upstream source: '+name)
  z.write(root/name,name)
 z.write('engine/android_adapter.lua','src/android_adapter.lua')
print('Engine:',len(chosen),'upstream Lua/manifest/license files;',path.stat().st_size,'bytes')
PY
