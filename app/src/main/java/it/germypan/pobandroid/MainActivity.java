package it.germypan.pobandroid;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

public final class MainActivity extends Activity {
    private static native void initEngine(byte[] root);
    private static native byte[] requestEngine(byte[] operation,byte[] input);
    private static native String runtimeVersion();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private JSONObject state;
    private LinearLayout root, body, nav;
    private TextView status, subtitle, passiveCount;
    private PassiveTreeView tree;
    private String tab="Panoramica";
    private boolean busy=true, loaded=false;
    private final int BG=0xff111311, PANEL=0xff201f1b, TEXT=0xfff1e9d9, MUTED=0xffb8b0a0, ACC=0xffd5a76a, BORDER=0xff524435, TEAL=0xff80c2b5;
    private final Map<String,Button> navButtons=new LinkedHashMap<>();
    interface Callback { void done(JSONObject data) throws Exception; }
    interface Answer { void done(String text); }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private static byte[] utf(String s){return s.getBytes(StandardCharsets.UTF_8);}
    private static JSONObject obj(Object...kv){JSONObject j=new JSONObject();try{for(int i=0;i<kv.length;i+=2)j.put((String)kv[i],kv[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
    private static JSONArray arr(JSONObject j,String key){JSONArray a=j.optJSONArray(key);return a==null?new JSONArray():a;}
    private TextView txt(String value,int sp,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private GradientDrawable panel(int top,int bottom,int stroke,int radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});
        d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private void styleButton(Button b,boolean selected){
        b.setTextColor(selected?0xffffe2ab:TEXT);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5a76a),
            panel(selected?0xff40321f:0xff2a2923,selected?0xff28221a:0xff1e201c,selected?ACC:BORDER,7),null));
        b.setPadding(dp(9),dp(8),dp(9),dp(8));
    }
    private Button btn(String label,Runnable task){
        Button b=new Button(this);b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));styleButton(b,false);
        b.setOnClickListener(v->{if(!busy)task.run();});return b;
    }
    private void addBtn(LinearLayout l,String label,Runnable task){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(46),1);p.setMargins(dp(2),dp(3),dp(2),dp(3));l.addView(btn(label,task),p);
    }
    private void section(LinearLayout l,String label){
        TextView t=txt(label,19,ACC);t.setTypeface(Typeface.create("serif",Typeface.BOLD));t.setPadding(dp(2),dp(12),0,dp(7));l.addView(t);
        View rule=new View(this);rule.setBackgroundColor(BORDER);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.bottomMargin=dp(6);l.addView(rule,p);
    }
    private void updateNav(){for(Map.Entry<String,Button> e:navButtons.entrySet())styleButton(e.getValue(),e.getKey().equals(tab));}
    private void tile(LinearLayout l,String name,String value,int color){
        LinearLayout cell=col();cell.setBackground(panel(0xff292722,0xff1c1d19,BORDER,8));
        cell.setPadding(dp(12),dp(8),dp(12),dp(8));
        cell.addView(txt(name,12,MUTED));
        TextView n=txt(value,22,color);n.setTypeface(Typeface.create("serif",Typeface.BOLD));n.setMaxLines(1);n.setAutoSizeTextTypeUniformWithConfiguration(13,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);cell.addView(n);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),dp(3),dp(3),dp(3));l.addView(cell,p);
    }
    private void legend(LinearLayout l,String name,int color){
        TextView t=txt("● "+name,12,color);t.setGravity(Gravity.CENTER);l.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void notifyError(Throwable e){status.setText("Errore · "+e.getMessage());new AlertDialog.Builder(this).setTitle("Operazione non riuscita").setMessage(String.valueOf(e.getMessage())).setPositiveButton("OK",null).show();}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        root=col();root.setBackground(panel(0xff1c1c18,BG,0,0));
        root.setPadding(dp(12),dp(8),dp(12),dp(8));
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(12),i.getSystemWindowInsetTop()+dp(5),dp(12),i.getSystemWindowInsetBottom()+dp(5));return i;});
        setContentView(root);
        LinearLayout header=row();
        TextView emblem=txt("◇",30,ACC);emblem.setGravity(Gravity.CENTER);header.addView(emblem,new LinearLayout.LayoutParams(dp(42),dp(50)));
        LinearLayout labels=col();TextView title=txt("Path of Building",22,ACC);title.setTypeface(Typeface.create("serif",Typeface.BOLD));title.setPadding(0,0,0,0);labels.addView(title);
        subtitle=txt("0.2.1 · Android",12,MUTED);subtitle.setMaxLines(2);subtitle.setPadding(0,0,0,dp(2));labels.addView(subtitle);header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        status=txt("Preparazione del motore e dei dati…",12,TEAL);status.setMaxLines(1);root.addView(status);
        HorizontalScrollView bar=new HorizontalScrollView(this);bar.setHorizontalScrollBarEnabled(false);
        nav=row();bar.addView(nav);root.addView(bar);
        for(String name:new String[]{"Panoramica","Passive","Build","Oggetti","Gemme","Config"}){
            Button bnav=btn(name.equals("Passive")?"Albero":name,()->switchTab(name));navButtons.put(name,bnav);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));p.setMargins(dp(2),0,dp(3),dp(6));nav.addView(bnav,p);
        }updateNav();
        body=col();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(txt("Al primo avvio vengono estratti i database locali. Attendi qualche secondo.",16,MUTED));
        worker.execute(()->{
            try {
                System.loadLibrary("pobnative");
                File dir=prepare();
                initEngine(utf(new File(dir,"src").getAbsolutePath()));
                JSONObject result=call("state",obj());
                runOnUiThread(()->{if(isDestroyed())return;loaded=true;busy=false;state=result;status.setText("Motore PoB2 pronto · "+runtimeVersion());render();});
            }catch(Throwable e){runOnUiThread(()->{if(isDestroyed())return;busy=false;notifyError(e);});}
        });
    }
    private File prepare() throws IOException{
        File dst=new File(getFilesDir(),"engine-4ca8cb2-v021"), marker=new File(dst,".complete");
        if(marker.isFile())return dst;
        dst.mkdirs();String prefix=dst.getCanonicalPath()+File.separator;
        long total=0;
        try(ZipInputStream zip=new ZipInputStream(getAssets().open("engine.zip"))){
            ZipEntry e;byte[] buffer=new byte[32768];
            while((e=zip.getNextEntry())!=null){
                File f=new File(dst,e.getName());
                if(!f.getCanonicalPath().startsWith(prefix))throw new IOException("Percorso dati non valido");
                if(e.isDirectory()){f.mkdirs();continue;}
                File parent=f.getParentFile();if(parent!=null)parent.mkdirs();
                try(OutputStream out=new FileOutputStream(f)){int n;while((n=zip.read(buffer))!=-1){total+=n;if(total>120L*1024*1024)throw new IOException("Database troppo grande");out.write(buffer,0,n);}}
                zip.closeEntry();
            }
        }
        try(OutputStream out=new FileOutputStream(marker)){out.write(utf("ok"));}
        return dst;
    }
    private JSONObject call(String op,JSONObject p)throws Exception{
        JSONObject r=new JSONObject(new String(requestEngine(utf(op),utf(p.toString())),StandardCharsets.UTF_8));
        if(!r.optBoolean("ok"))throw new IllegalStateException(r.optString("error","Errore motore"));
        return r.getJSONObject("data");
    }
    private void send(String op,JSONObject p,boolean changes,Callback done){
        if(busy||!loaded)return;busy=true;status.setText("Calcolo in corso…");
        worker.execute(()->{
            try{
                JSONObject result=call(op,p);
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    busy=false;status.setText("Pronto");
                    try{
                        if(changes){state=result;render();}
                        if(done!=null)done.done(result);
                    }catch(Exception e){notifyError(e);}
                });
            }catch(Throwable e){runOnUiThread(()->{if(isDestroyed())return;busy=false;notifyError(e);});}
        });
    }
    private void change(String op,JSONObject p){try{p.put("tree",tab.equals("Passive"));}catch(JSONException ignored){}send(op,p,true,null);}
    private void switchTab(String name){
        if(!loaded)return;
        if(!name.equals(tab)){clearTree();tab=name;}
        if(name.equals("Passive")&&!state.has("nodes"))send("state",obj("tree",true),true,null);else render();
    }
    private void clearTree(){if(tree!=null){tree.onPause();tree=null;}}
    private void render(){
        if(state==null)return;
        updateNav();
        subtitle.setText(state.optString("name")+" · Lv "+state.optInt("level")+" · "+state.optString("class")+" / "+state.optString("ascendancy"));
        if(tab.equals("Passive")&&tree!=null&&state.has("nodes")){tree.setData(arr(state,"nodes"));if(passiveCount!=null)passiveCount.setText(passiveSummary());return;}
        clearTree();body.removeAllViews();
        if(tab.equals("Passive")){renderTree();return;}
        ScrollView scroll=new ScrollView(this);LinearLayout content=col();scroll.addView(content);body.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        switch(tab){
            case "Build":renderBuild(content);break;
            case "Config":renderConfig(content);break;
            case "Oggetti":renderItems(content);break;
            case "Gemme":renderSkills(content);break;
            default:renderStats(content);
        }
    }
    private String number(JSONObject stats,String k){
        if(!stats.has(k))return "—";
        return String.format(Locale.ITALY,"%,.2f",stats.optDouble(k));
    }
    private void renderStats(LinearLayout l){
        JSONObject s=state.optJSONObject("stats"); if(s==null)return;
        section(l,"Panoramica build");
        LinearLayout r=row();tile(r,"DPS combinato",number(s,"CombinedDPS"),ACC);tile(r,"Vita",number(s,"Life"),0xffd9a28d);l.addView(r);
        r=row();tile(r,"EHP",number(s,"TotalEHP"),TEAL);tile(r,"Scudo energetico",number(s,"EnergyShield"),0xffa3bfdf);l.addView(r);
        section(l,"Statistiche");
        String[][] keys={{"DPS del colpo","TotalDPS"},{"Full DPS (gruppi inclusi)","FullDPS"},{"Mana","Mana"},{"Spirit","Spirit"},{"Block effettivo %","EffectiveBlockChance"},{"Leech vita / s","LifeLeechRateTotal"},{"Probabilità Shock sul colpo %","ShockChanceOnHit"},{"Moltiplicatore effetto Shock","ShockEffectMod"},{"Res. fuoco %","FireResist"},{"Res. freddo %","ColdResist"},{"Res. fulmine %","LightningResist"},{"Res. caos %","ChaosResist"},{"Armatura","Armour"},{"Evasione","Evasion"},{"Critico %","CritChance"}};
        for(String[] k:keys)statRow(l,k[0],number(s,k[1]));
        l.addView(txt("I valori assenti nel motore sono indicati con —. Risultati dipendenti dalla configurazione importata.",13,MUTED));
        l.addView(btn("Tutte le statistiche disponibili",()->{
            StringBuilder v=new StringBuilder();ArrayList<String> names=new ArrayList<>();s.keys().forEachRemaining(names::add);Collections.sort(names);for(String k:names)v.append(k).append(": ").append(number(s,k)).append("\n");
            showText("Output Lua originale",v.toString());
        }));
    }
    private void statRow(LinearLayout l,String label,String value){
        LinearLayout r=row();r.setPadding(dp(10),dp(4),dp(10),dp(4));r.setBackground(panel(0xff24231e,PANEL,0xff363127,5));
        TextView a=txt(label,15,MUTED),b=txt(value,16,TEXT);b.setGravity(Gravity.END);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        r.addView(a,new LinearLayout.LayoutParams(0,-2,1.4f));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(3);l.addView(r,rp);
    }
    private void renderBuild(LinearLayout l){
        section(l,"Build");
        LinearLayout r=row();addBtn(r,"Nuova",()->prompt("Nome build","Nuova build",false,name->change("new",obj("name",name))));addBtn(r,"Importa",()->prompt("Incolla codice PoB2 o XML","",true,text->change("import",obj("text",text,"name","Importata"))));l.addView(r);
        r=row();addBtn(r,"Salva",()->prompt("Nome del salvataggio",state.optString("name"),false,this::saveBuild));addBtn(r,"Apri",this::openBuild);l.addView(r);
        r=row();addBtn(r,"Esporta codice",()->send("exportCode",obj(),false,d->showText("Codice PoB2",d.getString("code"))));addBtn(r,"Esporta XML",()->send("exportXml",obj(),false,d->showText("XML PoB2",d.getString("xml"))));l.addView(r);
        l.addView(btn("Livello "+state.optInt("level"),()->prompt("Livello (1–100)",""+state.optInt("level"),false,v->{try{change("level",obj("level",Integer.parseInt(v)));}catch(NumberFormatException e){notifyError(e);}})));
        l.addView(btn("Classe: "+state.optString("class"),()->choose("Classe (reset passive)",arr(state,"classes"),"name",o->change("class",obj("id",o.optInt("id"))))));
        l.addView(btn("Ascendancy: "+state.optString("ascendancy"),()->choose("Ascendancy",arr(state,"ascendancies"),"name",o->change("ascendancy",obj("id",o.optInt("id"))))));
        l.addView(txt("Configurazioni, oggetti e gemme vengono importati dal codice PoB. In questa versione gli URL e l'accesso account non sono supportati.",14,MUTED));
    }
    private void renderConfig(LinearLayout l){
        section(l,"Configurazione combattimento");
        JSONObject cfg=state.optJSONObject("config");
        if(cfg==null)return;
        String[] bosses={"None","Boss","Pinnacle","Uber"};
        String[] labels={"Normale","Boss standard","Guardian / Pinnacle","Uber Pinnacle"};
        String selected=cfg.optString("boss");
        int idx=Arrays.asList(bosses).indexOf(selected);
        l.addView(btn("Nemico: "+(idx>=0?labels[idx]:selected),()->new AlertDialog.Builder(this).setTitle("Tipo di nemico").setSingleChoiceItems(labels,idx,(d,i)->{d.dismiss();change("configBoss",obj("value",bosses[i]));}).setNegativeButton("Annulla",null).show()));
        String[][] keys={{"Livello nemico","enemyLevel"},{"Resistenza al fuoco nemico %","enemyFireResist"},{"Resistenza al freddo nemico %","enemyColdResist"},{"Resistenza al fulmine nemico %","enemyLightningResist"},{"Resistenza al caos nemico %","enemyChaosResist"}};
        for(String[] k:keys){
            JSONObject v=cfg.optJSONObject(k[1]);if(v==null)continue;
            String value=v.optBoolean("explicit")?v.optString("value"):"Automatico ("+v.optString("default","—")+")";
            l.addView(btn(k[0]+": "+value,()->prompt(k[0]+" (vuoto = automatico)",v.optString("value",""),false,input->{
                String t=input.trim();
                try{change("configNumber",t.isEmpty()?obj("key",k[1],"clear",true):obj("key",k[1],"value",Integer.parseInt(t)));}
                catch(NumberFormatException e){notifyError(new IllegalArgumentException("Inserire un numero intero"));}})));
        }
        l.addView(txt("Le altre opzioni e i blocchi di modificatori importati sono conservati nel salvataggio XML.",13,MUTED));
    }
    private File saves(){File f=new File(getFilesDir(),"builds");f.mkdirs();return f;}
    private void saveBuild(String name){
        String cleaned=name.replaceAll("[^\\p{L}\\p{N} _.-]","_").trim();
        if(cleaned.isEmpty()||cleaned.equals(".")||cleaned.equals("..")){notifyError(new Exception("Nome non valido"));return;}
        File path=new File(saves(),cleaned+".xml");
        Runnable act=()->send("exportXml",obj(),false,d->{try(OutputStream o=new FileOutputStream(path)){o.write(utf(d.getString("xml")));}status.setText("Salvata: "+cleaned);});
        if(path.exists())new AlertDialog.Builder(this).setTitle("Sostituire il salvataggio?").setMessage(cleaned).setNegativeButton("No",null).setPositiveButton("Sì",(a,b)->act.run()).show();else act.run();
    }
    private void openBuild(){
        File[] files=saves().listFiles((dir,n)->n.endsWith(".xml"));if(files==null||files.length==0){status.setText("Nessuna build salvata");return;}
        String[] names=new String[files.length];for(int i=0;i<files.length;i++)names[i]=files[i].getName();
        new AlertDialog.Builder(this).setTitle("Apri build").setItems(names,(d,i)->{try(InputStream in=new FileInputStream(files[i]);ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)o.write(b,0,n);change("import",obj("text",new String(o.toByteArray(),StandardCharsets.UTF_8),"name",names[i].replace(".xml","")));}catch(IOException e){notifyError(e);}}).show();
    }
    private void renderItems(LinearLayout l){
        section(l,"Oggetti");
        l.addView(btn("Aggiungi oggetto da testo",()->prompt("Incolla l'oggetto copiato dal gioco","",true,v->change("addItem",obj("raw",v)))));
        JSONArray items=arr(state,"items");if(items.length()==0)l.addView(txt("Nessun oggetto.",15,MUTED));
        for(int i=0;i<items.length();i++){
            JSONObject it=items.optJSONObject(i);if(it==null)continue;int id=it.optInt("id");
            l.addView(txt(it.optString("name"),17,TEXT));
            StringBuilder equipped=new StringBuilder();JSONArray slots=arr(state,"slots");
            for(int j=0;j<slots.length();j++){JSONObject slot=slots.optJSONObject(j);if(slot!=null&&slot.optInt("item")==id)equipped.append(slot.optString("name")).append(" · ");}
            l.addView(txt(equipped.length()==0?"Non equipaggiato":equipped.toString(),13,MUTED));
            LinearLayout r=row();addBtn(r,"Dettagli",()->showText("Oggetto",it.optString("raw")));addBtn(r,"Equipaggia",()->choose("Slot",slots,"name",slot->change("equip",obj("id",id,"slot",slot.optString("name")))));addBtn(r,"Elimina",()->confirm("Eliminare oggetto?",()->change("deleteItem",obj("id",id))));l.addView(r);
        }
        section(l,"Slot");
        JSONArray slots=arr(state,"slots");for(int i=0;i<slots.length();i++){JSONObject slot=slots.optJSONObject(i);if(slot==null||slot.optInt("item")==0)continue;String name=slot.optString("name");l.addView(btn("Rimuovi da "+name,()->change("equip",obj("id",0,"slot",name))));}
    }
    private void renderSkills(LinearLayout l){
        section(l,"Gruppi gemme");
        l.addView(btn("Aggiungi gruppo gemme",()->prompt("Una gemma per riga: Nome livello/qualità quantità","Fireball 20/0 1",true,v->change("addSkill",obj("text",v)))));
        JSONArray groups=arr(state,"skills");
        for(int i=0;i<groups.length();i++){
            JSONObject g=groups.optJSONObject(i);if(g==null)continue;int id=g.optInt("id");
            l.addView(txt((id==state.optInt("mainGroup")?"★ ":"")+g.optString("label")+" · gruppo "+id,17,ACC));
            JSONArray gems=arr(g,"gems");for(int j=0;j<gems.length();j++){JSONObject gem=gems.optJSONObject(j);if(gem!=null)l.addView(txt(gem.optString("name")+" "+gem.optInt("level")+"/"+gem.optInt("quality")+(gem.optBoolean("enabled")?"":" (off)"),15,TEXT));}
            LinearLayout r=row();addBtn(r,"Principale",()->change("mainSkill",obj("id",id)));addBtn(r,g.optBoolean("enabled")?"Disabilita":"Abilita",()->change("toggleSkill",obj("id",id)));if(!g.optBoolean("generated"))addBtn(r,"Elimina",()->confirm("Eliminare gruppo?",()->change("removeSkill",obj("id",id))));l.addView(r);
        }
    }
    private String passiveSummary(){return "Passivi: "+state.optInt("passivePoints")+"   •   Ascendancy: "+state.optInt("ascendPoints");}
    private void renderTree(){
        passiveCount=txt(passiveSummary(),14,ACC);passiveCount.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));body.addView(passiveCount);
        LinearLayout r=row();addBtn(r,"Cerca",()->prompt("Cerca nodo","",false,q->{PassiveTreeView.Node n=tree.find(q);if(n==null){status.setText("Nodo non trovato");return;}tree.center(n);nodeDialog(n);}));
        addBtn(r,"Classe",()->tree.centerClass(state.optString("class")));addBtn(r,"Adatta",()->tree.fit());addBtn(r,"−",()->tree.zoom(0.65f));addBtn(r,"+",()->tree.zoom(1.55f));body.addView(r);
        tree=new PassiveTreeView(this,this::nodeDialog);tree.setData(arr(state,"nodes"));body.addView(tree,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout legend=row();legend(legend,"Allocato",ACC);legend(legend,"Adiacente",TEAL);legend(legend,"Non allocato",MUTED);body.addView(legend);
        body.addView(txt("Pizzica per zoom · trascina · tocca un nodo per dettagli",12,MUTED));
    }
    private void nodeDialog(PassiveTreeView.Node n){
        if(busy)return;
        StringBuilder text=new StringBuilder(n.type+" · ID "+n.id+"\n");
        for(int i=0;i<n.stats.length();i++)text.append(n.stats.optString(i)).append("\n");
        text.append(n.allocated?"Allocato":n.reachable?"Raggiungibile · percorso "+n.pathLength:"Non raggiungibile");
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(n.name).setMessage(text).setNegativeButton("Chiudi",null);
        if(!n.type.equals("ClassStart")&&!n.type.equals("AscendClassStart")&&(n.allocated||n.reachable)){
            b.setPositiveButton(n.allocated?"Dealloca":"Alloca",(d,i)->change("toggleNode",obj("id",n.id)));
            b.setNeutralButton("Confronta",(d,i)->send("compareNode",obj("id",n.id),false,result->showNodeComparison(n,result)));
        }
        b.show();
    }
    private void showNodeComparison(PassiveTreeView.Node n,JSONObject result){
        JSONObject stats=result.optJSONObject("stats");
        if(stats==null)return;
        StringBuilder text=new StringBuilder("Anteprima del motore originale — nessuna modifica applicata.\n");
        text.append("Percorso: ").append(result.optInt("pathLength")).append(" nodi\n\n");
        String[][] keys={{"DPS","TotalDPS"},{"Full DPS","FullDPS"},{"Block %","EffectiveBlockChance"},{"Leech vita/s","LifeLeechRateTotal"},{"Shock sul colpo %","ShockChanceOnHit"},{"Res. fuoco %","FireResist"},{"Res. freddo %","ColdResist"},{"Res. fulmine %","LightningResist"}};
        for(String[] k:keys){JSONObject v=stats.optJSONObject(k[1]);if(v!=null)text.append(String.format(Locale.ITALY,"%s: %,.2f → %,.2f (%+,.2f)\n",k[0],v.optDouble("before"),v.optDouble("after"),v.optDouble("delta")));}
        showText(n.name+" · confronto",text.toString());
    }
    interface Choice {void select(JSONObject o);}
    private void choose(String title,JSONArray a,String field,Choice cb){
        if(a.length()==0)return;String[] names=new String[a.length()];for(int i=0;i<names.length;i++)names[i]=a.optJSONObject(i).optString(field);
        new AlertDialog.Builder(this).setTitle(title).setItems(names,(d,i)->cb.select(a.optJSONObject(i))).show();
    }
    private void prompt(String title,String initial,boolean multiline,Answer cb){
        EditText e=new EditText(this);e.setText(initial);e.setTextColor(Color.WHITE);e.setSingleLine(!multiline);if(multiline)e.setMinLines(5);
        new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton("Annulla",null).setPositiveButton("OK",(d,i)->cb.done(e.getText().toString())).show();
    }
    private void confirm(String q,Runnable r){new AlertDialog.Builder(this).setTitle(q).setNegativeButton("No",null).setPositiveButton("Sì",(d,i)->r.run()).show();}
    private void showText(String title,String content){
        EditText e=new EditText(this);e.setText(content);e.setTextIsSelectable(true);e.setKeyListener(null);e.setMaxLines(16);
        new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton("Chiudi",null).setPositiveButton("Copia",(d,i)->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(title,content));status.setText("Copiato");}).show();
    }
    @Override protected void onPause(){super.onPause();if(tree!=null)tree.onPause();}
    @Override protected void onResume(){super.onResume();if(tree!=null)tree.onResume();}
    @Override protected void onDestroy(){super.onDestroy();worker.shutdown();}
}
