"""Compile/link the actual packaged GLES shaders using a software EGL ES2 context.
Optionally render a preview from real engine data with --preview path.
Linux test; not a substitute for testing the Android device/driver.
"""
import ctypes as C, ctypes.util, os, pathlib, sys, json, zipfile, tempfile, subprocess, array, math
os.environ.setdefault('EGL_PLATFORM','surfaceless')
egl=C.CDLL(ctypes.util.find_library('EGL') or 'libEGL.so.1')
gl=C.CDLL(ctypes.util.find_library('GLESv2') or 'libGLESv2.so.2')
I=C.c_int; U=C.c_uint; P=C.c_void_p; F=C.c_float; S=C.c_char_p
def bind(lib,name,result,*args):
 fn=getattr(lib,name);fn.restype=result;fn.argtypes=args;return fn
getdisplay=bind(egl,'eglGetDisplay',P,P)
initialize=bind(egl,'eglInitialize',U,P,C.POINTER(I),C.POINTER(I))
choose=bind(egl,'eglChooseConfig',U,P,C.POINTER(I),C.POINTER(P),I,C.POINTER(I))
api=bind(egl,'eglBindAPI',U,U)
surface=bind(egl,'eglCreatePbufferSurface',P,P,P,C.POINTER(I))
context=bind(egl,'eglCreateContext',P,P,P,P,C.POINTER(I))
current=bind(egl,'eglMakeCurrent',U,P,P,P,P)
D=getdisplay(None); major=I(); minor=I()
assert D and initialize(D,C.byref(major),C.byref(minor))
attrs=(I*13)(0x3033,1,0x3040,4,0x3024,8,0x3023,8,0x3022,8,0x3021,8,0x3038)
cfg=P(); count=I()
assert choose(D,attrs,C.byref(cfg),1,C.byref(count)) and count.value==1
assert api(0x30A0)
W,H=720,960
surf=surface(D,cfg,(I*5)(0x3057,W,0x3056,H,0x3038))
ctx=context(D,cfg,None,(I*3)(0x3098,2,0x3038))
assert surf and ctx and current(D,surf,surf,ctx)
create=bind(gl,'glCreateShader',U,U)
source=bind(gl,'glShaderSource',None,U,I,C.POINTER(S),C.POINTER(I))
compile_=bind(gl,'glCompileShader',None,U)
iv=bind(gl,'glGetShaderiv',None,U,U,C.POINTER(I))
log=bind(gl,'glGetShaderInfoLog',None,U,I,C.POINTER(I),P)
create_program=bind(gl,'glCreateProgram',U)
attach=bind(gl,'glAttachShader',None,U,U)
link=bind(gl,'glLinkProgram',None,U)
piv=bind(gl,'glGetProgramiv',None,U,U,C.POINTER(I))
plog=bind(gl,'glGetProgramInfoLog',None,U,I,C.POINTER(I),P)
root=pathlib.Path('app/src/main/assets/tree')
def shader(path,kind):
 sh=create(kind);src=S(path.read_bytes());source(sh,1,C.byref(src),None);compile_(sh);ok=I();iv(sh,0x8B81,C.byref(ok))
 if not ok.value:
  msg=C.create_string_buffer(4096);log(sh,4096,None,msg);raise AssertionError(str(path)+': '+msg.value.decode())
 return sh
programs={}
for k in ('scene','edge','node'):
 p=create_program()
 attach(p,shader(root/(k+'.vert'),0x8B31));attach(p,shader(root/(k+'.frag'),0x8B30));link(p);ok=I();piv(p,0x8B82,C.byref(ok))
 if not ok.value:
  msg=C.create_string_buffer(4096);plog(p,4096,None,msg);raise AssertionError(k+': '+msg.value.decode())
 programs[k]=p;print('PASS: GLES2 shader program',k)
if len(sys.argv)<3:sys.exit(0)
# Use the same positions, edge colors, type codes and layout calculations as the Java renderer.
with tempfile.TemporaryDirectory() as tmp:
 with zipfile.ZipFile('app/src/main/assets/engine.zip') as z:z.extractall(tmp)
 p=subprocess.Popen([sys.argv[1],str(pathlib.Path(tmp)/'src')],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True)
 out,_=p.communicate('state\t{"tree":true}\n')
 result=next(json.loads(l[7:]) for l in out.splitlines() if l.startswith('RESULT '))
 assert result['ok'];nodes=[n for n in result['data']['nodes'] if n['type']!='OnlyImage']
assert len(nodes)>1000
byid={n['id']:n for n in nodes}
types={'Notable':1,'Keystone':2,'Socket':3,'Mastery':4,'ClassStart':5,'AscendClassStart':5}
def kind(n):return types.get(n['type'],0)
def glyph(n):
 s=(n['name']+' '+str(n['stats'])).lower()
 for words,g in [('resistance armour evasion block defence;energy shield',2),('fire lightning cold elemental shock ignite',3),('life recovery leech',4),('strength dexterity intelligence attribute',5),('attack damage critical weapon',1)]:
  if any(w in s for w in words.replace(';energy shield','').split()) or g==2 and 'energy shield' in s:return g
 return 0
# Allocate a reachable node in preview colors only to check gold-state rendering.
selected=next(n for n in nodes if n['reachable'] and not n['allocated'] and n['pathLength']==1 and n['type']=='Normal')
selected['allocated']=True
edges=[];active=[];points=[]
for n in sorted(nodes,key=kind):
 points.extend([n['x'],n['y'],kind(n),2 if n['allocated'] else 1 if n['reachable'] and n['pathLength']<=1 else 0,glyph(n),1 if n['ascendancy'] else 0])
 for qid in n['links']:
  q=byid.get(qid)
  if not q or n['ascendancy']!=q['ascendancy'] or n['type']=='ClassStart' or q['type']=='ClassStart':continue
  a=n['allocated'] and q['allocated'];front=n['allocated'] and q['reachable'] and q['pathLength']<=1 or q['allocated'] and n['reachable'] and n['pathLength']<=1
  color=(.81,.56,.26) if a else (.27,.48,.45) if front else (.235,.218,.174)
  dst=active if a else edges
  centers=n.get('arcCenters')
  center=centers.get(str(qid)) if isinstance(centers,dict) else None
  if center:
   cx,cy=center;rad=math.hypot(n['x']-cx,n['y']-cy);rad2=math.hypot(q['x']-cx,q['y']-cy)
   if rad>0.01 and abs(rad-rad2)<max(1,rad*.02):
    angle=math.atan2(n['y']-cy,n['x']-cx);delta=(math.atan2(q['y']-cy,q['x']-cx)-angle+math.pi)%(2*math.pi)-math.pi
    steps=max(2,min(12,math.ceil(abs(delta)*5)));x,y=n['x'],n['y']
    for i in range(1,steps+1):
     nx,ny=(q['x'],q['y']) if i==steps else (cx+rad*math.cos(angle+delta*i/steps),cy+rad*math.sin(angle+delta*i/steps))
     dst.extend([x,y,*color,nx,ny,*color]);x,y=nx,ny
    continue
  dst.extend([n['x'],n['y'],*color,q['x'],q['y'],*color])
use=bind(gl,'glUseProgram',None,U);loc=bind(gl,'glGetUniformLocation',I,U,S);att=bind(gl,'glGetAttribLocation',I,U,S)
u2=bind(gl,'glUniform2f',None,I,F,F);u1=bind(gl,'glUniform1f',None,I,F)
enable=bind(gl,'glEnableVertexAttribArray',None,U);disable=bind(gl,'glDisableVertexAttribArray',None,U)
vertex=bind(gl,'glVertexAttribPointer',None,U,I,U,C.c_ubyte,I,P);draw=bind(gl,'glDrawArrays',None,U,I,I)
viewport=bind(gl,'glViewport',None,I,I,I,I);linew=bind(gl,'glLineWidth',None,F)
read=bind(gl,'glReadPixels',None,I,I,I,I,U,U,P);error=bind(gl,'glGetError',U)
viewport(0,0,W,H)
def render(p,mode,values,stride,attrs):
 buf=(F*len(values))(*values); al=[]
 for name,num,offset in attrs:
  k=att(p,name.encode());assert k>=0;k=int(k);al.append(k);enable(k);vertex(k,num,0x1406,0,stride*4,C.byref(buf,offset*4))
 draw(mode,0,len(values)//stride)
 for k in al:disable(k)
def draw_tree(cx,cy,scale,zoom):
 p=programs['scene'];use(p);u2(loc(p,b'uSize'),W,H);render(p,5,[-1,-1,1,-1,-1,1,1,1],2,[('aPos',2,0)])
 p=programs['edge'];use(p);u2(loc(p,b'uCenter'),cx,cy);u2(loc(p,b'uScale'),2*scale/W,-2*scale/H);linew(1)
 render(p,1,edges,5,[('aPos',2,0),('aColor',3,2)])
 if active:render(p,1,active,5,[('aPos',2,0),('aColor',3,2)])
 p=programs['node'];use(p);u2(loc(p,b'uCenter'),cx,cy);u2(loc(p,b'uScale'),2*scale/W,-2*scale/H)
 u1(loc(p,b'uZoom'),zoom);u1(loc(p,b'uMaxPoint'),72);render(p,0,points,6,[('aPos',2,0),('aInfo',4,2)])
 assert error()==0,'GLES error'
 data=(C.c_ubyte*(W*H*4))();read(0,0,W,H,0x1908,0x1401,data)
 return bytes(data)
minx=min(n['x'] for n in nodes);maxx=max(n['x'] for n in nodes);miny=min(n['y'] for n in nodes);maxy=max(n['y'] for n in nodes)
fit=.9*min(W/(maxx-minx),H/(maxy-miny))
from PIL import Image
for tag,cx,cy,scale,zoom in [('overview',(minx+maxx)/2,(miny+maxy)/2,fit,2.3),('detail',selected['x'],selected['y'],fit*10,23)]:
 im=Image.frombytes('RGBA',(W,H),draw_tree(cx,cy,scale,zoom)).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
 im.save(sys.argv[2]+'-'+tag+'.png')
print(f'PASS: offscreen real-tree rendering ({len(nodes)} nodes), including zoomed original sigils')
