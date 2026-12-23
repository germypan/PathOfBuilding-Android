import json,pathlib,subprocess,sys,tempfile,zipfile,math
apkroot=pathlib.Path('app/src/main/assets/engine.zip').resolve()
with tempfile.TemporaryDirectory() as tmp:
 with zipfile.ZipFile(apkroot) as z:z.extractall(tmp)
 p=subprocess.Popen([sys.argv[1],str(pathlib.Path(tmp)/'src')],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,bufsize=1)
 def call(op,**args):
  p.stdin.write(op+'\t'+json.dumps(args)+'\n');p.stdin.flush()
  for line in p.stdout:
   if line.startswith('RESULT '):
    result=json.loads(line[7:])
    if not result['ok']:raise AssertionError(op+': '+result['error'])
    return result['data']
   print(line.rstrip(),flush=True)
  raise RuntimeError('engine stopped')
 try:
  s=call('state',tree=True);print('Initial',s['stats']['Life'],s['class'],len(s['nodes']),flush=True)
  assert s['stats']['Life']>0 and len(s['nodes'])>1000
  baseline=s['stats']['Life']
  s=call('level',level=55);assert s['level']==55 and s['stats']['Life']>baseline
  s=call('configBoss',value='None');assert s['config']['boss']=='None'
  s=call('configNumber',key='enemyLightningResist',value=0);assert s['config']['enemyLightningResist']['value']==0
  s=call('configNumber',key='enemyLightningResist',clear=True);assert not s['config']['enemyLightningResist']['explicit']
  s=call('addItem',raw='Rarity: Rare\nTest Ring\nRuby Ring\n+1000 to maximum Life')
  print('Item',s['stats']['Life'],s['items'],flush=True);assert len(s['items'])>=1 and s['stats']['Life']>baseline+1000
  s=call('addSkill',text='Fireball 20/0 1');print('Skill',s['mainGroup'],s['stats'].get('TotalDPS'),flush=True);assert s['stats']['TotalDPS']>0
  s=call('state',tree=True); n=next(n for n in s['nodes'] if n['reachable'] and n['pathLength']==1 and not n['free'] and not n['allocated'] and n['type'] not in ('ClassStart','AscendClassStart') and not n['ascendancy'])
  points=s['passivePoints']; preview=call('compareNode',id=n['id']); assert preview['id']==n['id'] and preview['stats']; assert call('state')['passivePoints']==points
  print('Candidate',n['id'],n['name'],n['type'],points,flush=True);s=call('toggleNode',id=n['id']);assert s['passivePoints']>points,(points,s['passivePoints'])
  s=call('toggleNode',id=n['id']);assert s['passivePoints']==points
  expected=call('state')['stats']; code=call('exportCode')['code']; xml=call('exportXml')['xml'];assert len(code)>50 and '<PathOfBuilding2>' in xml
  call('new'); loaded=call('import',text=code,name='Round trip');assert loaded['level']==55
  for k in ['Life','TotalDPS','EffectiveBlockChance']:
   if k in expected:assert math.isclose(loaded['stats'][k],expected[k],rel_tol=1e-8,abs_tol=1e-8),(k,loaded['stats'][k],expected[k])
  loaded=call('import',text=xml,name='XML');assert loaded['stats']['Life']==expected['Life']
  print('PASS: full PoB2 startup, level, item, skill DPS, passive allocation/deallocation, XML and code round trips',flush=True)
 finally:
  p.stdin.close(); p.wait(timeout=20)
