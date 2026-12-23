package it.germypan.pobandroid;

import android.content.Context;
import android.opengl.*;
import android.view.*;
import org.json.*;
import java.util.*;
import java.nio.*;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;
import static android.opengl.GLES20.*;

final class PassiveTreeView extends GLSurfaceView implements GLSurfaceView.Renderer {
    interface Selection {void selected(Node n);}
    static final class Node {
        int id,pathLength;float x,y;String name,type;boolean allocated,reachable;JSONArray stats,links;
        Node(JSONObject o){id=o.optInt("id");x=(float)o.optDouble("x");y=(float)o.optDouble("y");name=o.optString("name");type=o.optString("type");allocated=o.optBoolean("allocated");reachable=o.optBoolean("reachable");pathLength=o.optInt("pathLength");stats=o.optJSONArray("stats");links=o.optJSONArray("links");if(stats==null)stats=new JSONArray();if(links==null)links=new JSONArray();}
    }
    private final Selection selection;
    private volatile Node[] nodes=new Node[0];
    private volatile float cx,cy,scale=0.03f;
    private float minX,maxX,minY,maxY,fitScale=.03f; private boolean fitted=false;
    private int program,posAttr,colorAttr,centerUniform,scaleUniform,pointUniform,roundUniform;
    private int width=1,height=1;
    private FloatBuffer lines,points;private int lineCount,pointCount;
    private final ScaleGestureDetector pinch;
    private float lastX,lastY,downX,downY;private boolean moved;
    PassiveTreeView(Context c,Selection listener){
        super(c);selection=listener;
        setEGLContextClientVersion(2);setRenderer(this);setRenderMode(RENDERMODE_WHEN_DIRTY);
        pinch=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                float old=scale;float s=Math.max(fitScale*.4f,Math.min(fitScale*100f,old*d.getScaleFactor()));
                float dx=d.getFocusX()-getWidth()/2f,dy=d.getFocusY()-getHeight()/2f;
                cx+=dx/old-dx/s;cy+=dy/old-dy/s;scale=s;moved=true;requestRender();return true;
            }
        });
    }
    void setData(JSONArray data){
        ArrayList<Node> list=new ArrayList<>();HashMap<Integer,Node> map=new HashMap<>();
        float ax=Float.POSITIVE_INFINITY,bx=Float.NEGATIVE_INFINITY,ay=ax,by=bx;
        for(int i=0;i<data.length();i++){JSONObject o=data.optJSONObject(i);if(o==null)continue;Node n=new Node(o);if(!Float.isFinite(n.x)||!Float.isFinite(n.y))continue;list.add(n);map.put(n.id,n);ax=Math.min(ax,n.x);bx=Math.max(bx,n.x);ay=Math.min(ay,n.y);by=Math.max(by,n.y);}
        if(list.isEmpty())return;
        minX=ax;maxX=bx;minY=ay;maxY=by;nodes=list.toArray(new Node[0]);
        int edges=0;for(Node n:nodes)edges+=n.links.length();
        FloatBuffer lp=buffer(edges*2*5),pp=buffer(nodes.length*5);int lc=0;
        for(Node n:nodes){
            float r=n.allocated?.98f:n.reachable?.32f:.43f,g=n.allocated?.70f:n.reachable?.84f:.52f,b=n.allocated?.25f:n.reachable?.62f:.62f;
            pp.put(n.x).put(n.y).put(r).put(g).put(b);
            for(int j=0;j<n.links.length();j++){Node q=map.get(n.links.optInt(j));if(q==null)continue;boolean a=n.allocated&&q.allocated;float lr=a?.90f:.25f,lg=a?.65f:.32f,lb=a?.22f:.40f;lp.put(n.x).put(n.y).put(lr).put(lg).put(lb);lp.put(q.x).put(q.y).put(lr).put(lg).put(lb);lc+=2;}
        }
        pp.flip();lp.flip();final int count=lc,pc=nodes.length;
        queueEvent(()->{lines=lp;points=pp;lineCount=count;pointCount=pc;});
        if(!fitted&&getWidth()>1&&getHeight()>1)fit();
        requestRender();
    }
    private FloatBuffer buffer(int n){return ByteBuffer.allocateDirect(Math.max(1,n)*4).order(ByteOrder.nativeOrder()).asFloatBuffer();}
    void fit(){if(nodes.length==0)return;cx=(minX+maxX)/2;cy=(minY+maxY)/2;fitScale=.90f*Math.min(Math.max(1,getWidth())/Math.max(1,maxX-minX),Math.max(1,getHeight())/Math.max(1,maxY-minY));scale=fitScale;fitted=true;requestRender();}
    void center(Node n){cx=n.x;cy=n.y;scale=Math.max(scale,fitScale*12);requestRender();}
    Node find(String q){String s=q.trim().toLowerCase(Locale.ROOT);if(s.isEmpty())return null;for(Node n:nodes)if(n.name.toLowerCase(Locale.ROOT).equals(s))return n;for(Node n:nodes)if(n.name.toLowerCase(Locale.ROOT).contains(s))return n;return null;}
    private Node closest(float x,float y){Node best=null;float d=28*getResources().getDisplayMetrics().density;float limit=d*d;for(Node n:nodes){float dx=(n.x-cx)*scale+getWidth()/2f-x,dy=(n.y-cy)*scale+getHeight()/2f-y;float dist=dx*dx+dy*dy;if(dist<limit){best=n;limit=dist;}}return best;}
    @Override public boolean onTouchEvent(MotionEvent e){
        pinch.onTouchEvent(e);switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:downX=lastX=e.getX();downY=lastY=e.getY();moved=false;return true;
            case MotionEvent.ACTION_POINTER_DOWN:moved=true;return true;
            case MotionEvent.ACTION_MOVE:
                if(e.getPointerCount()==1&&!pinch.isInProgress()){float x=e.getX(),y=e.getY();if(Math.hypot(x-downX,y-downY)>8)moved=true;if(moved){cx-=(x-lastX)/scale;cy-=(y-lastY)/scale;requestRender();}lastX=x;lastY=y;}return true;
            case MotionEvent.ACTION_POINTER_UP:moved=true;int remain=e.getActionIndex()==0?1:0;lastX=e.getX(remain);lastY=e.getY(remain);return true;
            case MotionEvent.ACTION_UP:if(!moved){Node n=closest(e.getX(),e.getY());if(n!=null)selection.selected(n);}performClick();return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
    private int shader(int t,String s){int id=glCreateShader(t);glShaderSource(id,s);glCompileShader(id);int[] ok=new int[1];glGetShaderiv(id,GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(id));return id;}
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        String vs="attribute vec2 aPos; attribute vec3 aColor; uniform vec2 uCenter; uniform vec2 uScale; uniform float uPoint; varying vec3 vColor; void main(){gl_Position=vec4((aPos-uCenter)*uScale,0.0,1.0);gl_PointSize=uPoint;vColor=aColor;}";
        String fs="precision mediump float; varying vec3 vColor; uniform float uRound; void main(){if(uRound>0.5&&distance(gl_PointCoord,vec2(0.5))>0.5)discard;gl_FragColor=vec4(vColor,1.0);}";
        int a=shader(GL_VERTEX_SHADER,vs),b=shader(GL_FRAGMENT_SHADER,fs);program=glCreateProgram();glAttachShader(program,a);glAttachShader(program,b);glLinkProgram(program);glDeleteShader(a);glDeleteShader(b);
        posAttr=glGetAttribLocation(program,"aPos");colorAttr=glGetAttribLocation(program,"aColor");centerUniform=glGetUniformLocation(program,"uCenter");scaleUniform=glGetUniformLocation(program,"uScale");pointUniform=glGetUniformLocation(program,"uPoint");roundUniform=glGetUniformLocation(program,"uRound");
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){width=Math.max(1,w);height=Math.max(1,h);glViewport(0,0,width,height);if(!fitted)post(this::fit);}
    private void draw(FloatBuffer data,int count,int mode,boolean round){
        if(data==null||count==0)return;data.position(0);glVertexAttribPointer(posAttr,2,GL_FLOAT,false,20,data);glEnableVertexAttribArray(posAttr);
        data.position(2);glVertexAttribPointer(colorAttr,3,GL_FLOAT,false,20,data);glEnableVertexAttribArray(colorAttr);
        glUniform1f(roundUniform,round?1:0);glDrawArrays(mode,0,count);data.position(0);
    }
    @Override public void onDrawFrame(GL10 gl){
        glClearColor(.055f,.08f,.12f,1);glClear(GL_COLOR_BUFFER_BIT);glUseProgram(program);
        float s=scale;glUniform2f(centerUniform,cx,cy);glUniform2f(scaleUniform,2*s/width,-2*s/height);glUniform1f(pointUniform,Math.max(2,Math.min(16,3*s/Math.max(.0001f,fitScale))));
        glLineWidth(1f);draw(lines,lineCount,GL_LINES,false);draw(points,pointCount,GL_POINTS,true);
    }
}
