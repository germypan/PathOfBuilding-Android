package it.germypan.pobandroid;

import android.content.Context;
import android.opengl.*;
import android.view.*;
import org.json.*;
import java.util.*;
import java.nio.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;
import static android.opengl.GLES20.*;

final class PassiveTreeView extends GLSurfaceView implements GLSurfaceView.Renderer {
    interface Selection {void selected(Node n);}
    static final class Node {
        int id,pathLength;float x,y;String name,type,ascendancy;boolean allocated,reachable;JSONArray stats,links;JSONObject arcCenters;
        Node(JSONObject o){id=o.optInt("id");x=(float)o.optDouble("x");y=(float)o.optDouble("y");name=o.optString("name");type=o.optString("type");ascendancy=o.optString("ascendancy");allocated=o.optBoolean("allocated");reachable=o.optBoolean("reachable");pathLength=o.optInt("pathLength");stats=o.optJSONArray("stats");links=o.optJSONArray("links");arcCenters=o.optJSONObject("arcCenters");if(stats==null)stats=new JSONArray();if(links==null)links=new JSONArray();}
    }
    private final Selection selection;
    private volatile Node[] nodes=new Node[0];
    private volatile float cx,cy,scale=0.03f;
    private float minX,maxX,minY,maxY,fitScale=.03f; private boolean fitted=false;
    private int sceneProgram,edgeProgram,nodeProgram;
    private float maxPoint=48f;
    private final FloatBuffer quad=buffer(8);
    private FloatBuffer activeLines;
    private int activeCount;
    private final float density;
    private int width=1,height=1;
    private FloatBuffer lines,points;private int lineCount,pointCount;
    private final ScaleGestureDetector pinch;
    private float lastX,lastY,downX,downY;private boolean moved;
    PassiveTreeView(Context c,Selection listener){
        super(c);selection=listener;density=c.getResources().getDisplayMetrics().density;quad.put(new float[]{-1,-1,1,-1,-1,1,1,1}).flip();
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
        for(int i=0;i<data.length();i++){JSONObject o=data.optJSONObject(i);if(o==null)continue;Node n=new Node(o);if(!Float.isFinite(n.x)||!Float.isFinite(n.y)||n.type.equals("OnlyImage"))continue;list.add(n);map.put(n.id,n);ax=Math.min(ax,n.x);bx=Math.max(bx,n.x);ay=Math.min(ay,n.y);by=Math.max(by,n.y);}
        if(list.isEmpty())return;
        minX=ax;maxX=bx;minY=ay;maxY=by;nodes=list.toArray(new Node[0]);
        int edges=0;for(Node n:nodes)edges+=n.links.length();
        FloatBuffer lp=buffer(edges*2*5*12),ap=buffer(edges*2*5*12),pp=buffer(nodes.length*6);int lc=0,ac=0;
        // Draw ordinary nodes first, with keystones, sockets and class anchors on top.
        list.sort(Comparator.comparingInt(PassiveTreeView::kind));
        for(Node n:list){
            pp.put(n.x).put(n.y).put(kind(n)).put(n.allocated?2f:n.reachable&&n.pathLength<=1?1f:0f).put(glyph(n)).put(n.ascendancy.isEmpty()?0f:1f);
            for(int j=0;j<n.links.length();j++){
                Node q=map.get(n.links.optInt(j));if(q==null||!n.ascendancy.equals(q.ascendancy)||n.type.equals("ClassStart")||q.type.equals("ClassStart"))continue;
                boolean active=n.allocated&&q.allocated;
                boolean frontier=(n.allocated&&q.reachable&&q.pathLength<=1)||(q.allocated&&n.reachable&&n.pathLength<=1);
                FloatBuffer dst=active?ap:lp;
                float r=active?.81f:frontier?.27f:.235f,g=active?.56f:frontier?.48f:.218f,b=active?.26f:frontier?.45f:.174f;
                int vertices=connector(dst,n,q,r,g,b);
                if(active)ac+=vertices;else lc+=vertices;
            }
        }
        pp.flip();lp.flip();ap.flip();final int count=lc,active=ac,pc=nodes.length;
        queueEvent(()->{lines=lp;activeLines=ap;points=pp;lineCount=count;activeCount=active;pointCount=pc;});
        if(!fitted&&getWidth()>1&&getHeight()>1)fit();
        requestRender();
    }
    private static void edgeVertex(FloatBuffer dst,float x,float y,float r,float g,float b){dst.put(x).put(y).put(r).put(g).put(b);}
    private static int connector(FloatBuffer dst,Node n,Node q,float r,float g,float b){
        JSONArray center=n.arcCenters==null?null:n.arcCenters.optJSONArray(String.valueOf(q.id));
        if(center!=null){
            double cx=center.optDouble(0),cy=center.optDouble(1),rad=Math.hypot(n.x-cx,n.y-cy),rad2=Math.hypot(q.x-cx,q.y-cy);
            if(Double.isFinite(rad)&&rad>0.01&&Math.abs(rad-rad2)<Math.max(1,rad*.02)){
                double a=Math.atan2(n.y-cy,n.x-cx),delta=Math.atan2(q.y-cy,q.x-cx)-a;
                while(delta>Math.PI)delta-=2*Math.PI;while(delta< -Math.PI)delta+=2*Math.PI;
                int steps=Math.max(2,Math.min(12,(int)Math.ceil(Math.abs(delta)*5)));
                float x=n.x,y=n.y;
                for(int i=1;i<=steps;i++){
                    double angle=a+delta*i/steps;float nx=i==steps?q.x:(float)(cx+rad*Math.cos(angle)),ny=i==steps?q.y:(float)(cy+rad*Math.sin(angle));
                    edgeVertex(dst,x,y,r,g,b);edgeVertex(dst,nx,ny,r,g,b);x=nx;y=ny;
                }
                return steps*2;
            }
        }
        edgeVertex(dst,n.x,n.y,r,g,b);edgeVertex(dst,q.x,q.y,r,g,b);return 2;
    }
    private static int kind(Node n){
        switch(n.type){case "Notable":return 1;case "Keystone":return 2;case "Socket":return 3;case "Mastery":return 4;case "ClassStart":case "AscendClassStart":return 5;default:return 0;}
    }
    // Original category sigils; real node names/stats remain the authoritative description.
    private static int glyph(Node n){
        String s=(n.name+" "+n.stats.toString()).toLowerCase(Locale.ROOT);
        if(s.contains("resistance")||s.contains("armour")||s.contains("evasion")||s.contains("block")||s.contains("energy shield")||s.contains("defence"))return 2;
        if(s.contains("fire")||s.contains("lightning")||s.contains("cold")||s.contains("elemental")||s.contains("shock")||s.contains("ignite"))return 3;
        if(s.contains("life")||s.contains("recovery")||s.contains("leech"))return 4;
        if(s.contains("strength")||s.contains("dexterity")||s.contains("intelligence")||s.contains("attribute"))return 5;
        if(s.contains("attack")||s.contains("damage")||s.contains("critical")||s.contains("weapon"))return 1;
        return 0;
    }
    void zoom(float factor){scale=Math.max(fitScale*.4f,Math.min(fitScale*100f,scale*factor));requestRender();}
    void centerClass(String name){
        for(Node n:nodes)if(n.type.equals("ClassStart")&&n.allocated){center(n);return;}
        for(Node n:nodes)if(n.type.equals("ClassStart")&&n.name.equalsIgnoreCase(name)){center(n);return;}
        Node n=find(name);if(n!=null)center(n);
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
    private String source(String name){
        try(InputStream in=getContext().getAssets().open("tree/"+name);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int read;while((read=in.read(buf))!=-1)out.write(buf,0,read);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }catch(IOException e){throw new IllegalStateException("Tree shader: "+name,e);}
    }
    private int shader(int t,String s){int id=glCreateShader(t);glShaderSource(id,s);glCompileShader(id);int[] ok=new int[1];glGetShaderiv(id,GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(id));return id;}
    private int program(String prefix){
        int a=shader(GL_VERTEX_SHADER,source(prefix+".vert")),b=shader(GL_FRAGMENT_SHADER,source(prefix+".frag"));
        int p=glCreateProgram();glAttachShader(p,a);glAttachShader(p,b);glLinkProgram(p);glDeleteShader(a);glDeleteShader(b);
        int[] ok=new int[1];glGetProgramiv(p,GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        sceneProgram=program("scene");edgeProgram=program("edge");nodeProgram=program("node");
        float[] range=new float[2];glGetFloatv(GL_ALIASED_POINT_SIZE_RANGE,range,0);
        maxPoint=Math.min(range[1],Math.max(32f,24f*density));
        glDisable(GL_DEPTH_TEST);
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){width=Math.max(1,w);height=Math.max(1,h);glViewport(0,0,width,height);if(!fitted)post(this::fit);}
    private void transform(int p,float s){
        glUniform2f(glGetUniformLocation(p,"uCenter"),cx,cy);
        glUniform2f(glGetUniformLocation(p,"uScale"),2*s/width,-2*s/height);
    }
    private void edge(FloatBuffer data,int count){
        if(data==null||count==0)return;
        int pos=glGetAttribLocation(edgeProgram,"aPos"),color=glGetAttribLocation(edgeProgram,"aColor");
        data.position(0);glVertexAttribPointer(pos,2,GL_FLOAT,false,20,data);glEnableVertexAttribArray(pos);
        data.position(2);glVertexAttribPointer(color,3,GL_FLOAT,false,20,data);glEnableVertexAttribArray(color);
        glDrawArrays(GL_LINES,0,count);glDisableVertexAttribArray(pos);glDisableVertexAttribArray(color);data.position(0);
    }
    @Override public void onDrawFrame(GL10 gl){
        glClearColor(.035f,.038f,.04f,1);glClear(GL_COLOR_BUFFER_BIT);
        glUseProgram(sceneProgram);glUniform2f(glGetUniformLocation(sceneProgram,"uSize"),width,height);
        int bg=glGetAttribLocation(sceneProgram,"aPos");quad.position(0);glVertexAttribPointer(bg,2,GL_FLOAT,false,0,quad);glEnableVertexAttribArray(bg);glDrawArrays(GL_TRIANGLE_STRIP,0,4);glDisableVertexAttribArray(bg);
        float s=scale;
        glUseProgram(edgeProgram);transform(edgeProgram,s);glLineWidth(1f);edge(lines,lineCount);
        glLineWidth(Math.max(1f,Math.min(3f,1f+s/Math.max(.0001f,fitScale)*.16f)));edge(activeLines,activeCount);
        if(points==null||pointCount==0)return;
        glUseProgram(nodeProgram);transform(nodeProgram,s);
        glUniform1f(glGetUniformLocation(nodeProgram,"uZoom"),Math.max(2.2f,Math.min(34f,(2.3f*s/Math.max(.0001f,fitScale)))));
        glUniform1f(glGetUniformLocation(nodeProgram,"uMaxPoint"),maxPoint);
        int pos=glGetAttribLocation(nodeProgram,"aPos"),info=glGetAttribLocation(nodeProgram,"aInfo");
        points.position(0);glVertexAttribPointer(pos,2,GL_FLOAT,false,24,points);glEnableVertexAttribArray(pos);
        points.position(2);glVertexAttribPointer(info,4,GL_FLOAT,false,24,points);glEnableVertexAttribArray(info);
        glDrawArrays(GL_POINTS,0,pointCount);glDisableVertexAttribArray(pos);glDisableVertexAttribArray(info);points.position(0);
    }
}
