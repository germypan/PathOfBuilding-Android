"""Cross-check XML import and selected upstream stats against upstream HeadlessWrapper.
Usage: python3 tests/test_parity.py path/to/engine-cli path/to/engine.zip
Works on Linux; not a claim of device parity. Reference fixture setups adapted from
PoB upstream TestAilments, TestDefence and TestLeech tests (see packaged license).
"""
import json
import math
import pathlib
import subprocess
import sys
import tempfile
import zipfile

class Session:
    def __init__(self, cli, folder):
        self.p = subprocess.Popen([str(cli), str(folder)], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                  text=True, bufsize=1)
    def call(self, operation, **payload):
        self.p.stdin.write(operation+"\t"+json.dumps(payload)+"\n")
        self.p.stdin.flush()
        for line in self.p.stdout:
            for marker in ('@RESULT@', 'RESULT '):
                if line.startswith(marker):
                    result=json.loads(line[len(marker):])
                    assert result['ok'], (operation, result.get('error'))
                    return result['data']
        raise RuntimeError("Engine terminated")
    def close(self):
        self.p.stdin.close()
        if self.p.wait(timeout=30):
            raise RuntimeError("Engine exit failure")

def main():
    cli=pathlib.Path(sys.argv[1]).resolve()
    engine=pathlib.Path(sys.argv[2]).resolve()
    with tempfile.TemporaryDirectory() as work:
        work=pathlib.Path(work)
        for directory in ('reference','android'):
            (work/directory).mkdir()
            with zipfile.ZipFile(engine) as z:
                z.extractall(work/directory)
        (work/'reference/src/android_adapter.lua').write_text(
            pathlib.Path(__file__).with_name('reference_fixtures.lua').read_text())
        ref=Session(cli, work/'reference/src')
        android=Session(cli, work/'android/src')
        try:
            for name,key in [('shock','ShockChanceOnHit'),('leech','LifeLeechRateTotal')]:
                expected=ref.call(name)
                assert expected['stats'][key]>0, (name,key,expected['stats'])
                assert expected['stats']['EffectiveBlockChance']>0
                actual=android.call('import',text=expected['xml'],name=name)['stats']
                for stat,value in sorted(expected['stats'].items()):
                    assert stat in actual and math.isclose(actual[stat],value,rel_tol=1e-8,abs_tol=1e-8), (
                        name,stat,actual.get(stat),value)
                code=android.call('exportCode')['code']
                android.call('new')
                exported=android.call('import',text=code,name=name)['stats']
                for stat,value in expected['stats'].items():
                    assert math.isclose(exported[stat],value,rel_tol=1e-8,abs_tol=1e-8), (name,stat)
                print(f"PASS {name}: {len(expected['stats'])} stats, block={actual['EffectiveBlockChance']}, {key}={actual[key]}, DPS={actual['TotalDPS']}, EHP={actual['TotalEHP']}",flush=True)
        finally:
            ref.close()
            android.close()
if __name__=="__main__":
    main()
