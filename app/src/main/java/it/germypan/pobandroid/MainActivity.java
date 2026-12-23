package it.germypan.pobandroid;

import android.app.Activity;
import android.os.Bundle;
import android.opengl.GLSurfaceView;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.Locale;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.egl.EGLConfig;

public final class MainActivity extends Activity {
    private static native double evaluate(byte[] upstream, byte[] adapter, double base, double inc, double more);
    private static native String runtimeVersion();
    private static native void drawBars(int w, int h, double base, double result);
    private byte[] upstream, adapter;
    private GLSurfaceView surface;
    private TextView values, status;
    private SeekBar base, inc, more;
    private volatile double baseValue=100, result=195;
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String s, int size) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE);
        t.setPadding(0,dp(5),0,dp(5)); return t;
    }
    private byte[] asset(String path) throws IOException {
        try(InputStream in=getAssets().open(path); ByteArrayOutputStream out=new ByteArrayOutputStream()) { byte[] buffer=new byte[8192]; int n; while((n=in.read(buffer))!=-1) out.write(buffer,0,n); return out.toByteArray(); }
    }
    private SeekBar control(LinearLayout layout, String label, int max, int initial) {
        layout.addView(text(label, 15)); SeekBar s=new SeekBar(this);
        s.setMax(max); s.setProgress(initial); layout.addView(s);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar,int progress, boolean fromUser) { refresh(); }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        }); return s;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        LinearLayout layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20),dp(32),dp(20),dp(24)); layout.setBackgroundColor(Color.rgb(17,23,32));
        scroll.addView(layout); setContentView(scroll);
        layout.addView(text("PoB2 Android Lab",26));
        layout.addView(text("0.0.1 — Test nativo di compatibilità",15));
        status=text("Inizializzazione",14); layout.addView(status);
        try {
            System.loadLibrary("pobnative");
            upstream=asset("lua/CalcTools.lua"); adapter=asset("lua/bridge.lua");
            double test=evaluate(upstream,adapter,100,50,30);
            if(Math.abs(test-195)>1e-8) throw new IllegalStateException("Self-test non superato: "+test);
            status.setText(runtimeVersion()+" · ARM64 · self-test Lua superato");
        } catch(IOException | RuntimeException | LinkageError e) {
            status.setText("Errore di inizializzazione: "+e); return;
        }
        layout.addView(text("Test con modificatori sintetici (non DPS di una build)",16));
        base=control(layout,"Valore base",1000,100);
        inc=control(layout,"Increased (%)",300,50);
        more=control(layout,"More (%)",200,30);
        values=text("",19); layout.addView(values);
        layout.addView(text("Blu: base  •  Verde: risultato Lua originale",14));
        surface=new GLSurfaceView(this);
        surface.setEGLContextClientVersion(2);
        surface.setRenderer(new GLSurfaceView.Renderer() {
            int w,h;
            public void onSurfaceCreated(GL10 gl,EGLConfig config) {
                String version=gl.glGetString(GL10.GL_VERSION);
                runOnUiThread(new Runnable() { public void run() { status.setText(runtimeVersion()+" · self-test Lua OK\n"+version); } });
            }
            public void onSurfaceChanged(GL10 gl,int width,int height) { w=width; h=height; }
            public void onDrawFrame(GL10 gl) { drawBars(w,h,baseValue,result); }
        });
        surface.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        layout.addView(surface,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(150)));
        layout.addView(text("Non include ancora albero, oggetti, importazione o calcolo completo. Progetto indipendente, non ufficiale.",14));
        refresh();
    }
    private void refresh() {
        if(base==null || inc==null || more==null || values==null) return;
        try {
            double b=base.getProgress(), i=inc.getProgress(), m=more.getProgress();
            double calculated=evaluate(upstream,adapter,b,i,m);
            baseValue=b; result=calculated;
            values.setText(String.format(Locale.ITALY,"Base %.0f · +%.0f%% inc · +%.0f%% more\nRisultato: %.2f",b,i,m,result));
            if(surface!=null) surface.requestRender();
        } catch(RuntimeException e) { values.setText("Errore Lua: "+e.getMessage()); }
    }
    @Override protected void onPause() { super.onPause(); if(surface!=null) surface.onPause(); }
    @Override protected void onResume() { super.onResume(); if(surface!=null) surface.onResume(); }
}
