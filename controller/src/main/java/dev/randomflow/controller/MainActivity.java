package dev.randomflow.controller;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import dev.randomflow.engine.Planner;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    static final String ACTION="dev.randomflow.RUN_TEST", PERMISSION="dev.randomflow.permission.TEST";
    static final int REQUEST=42;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Set<String> excluded=new HashSet<>();
    final List<App> installed=new ArrayList<>(), approved=new ArrayList<>();
    LinearLayout root, chips; Spinner chooser, mode, duration; EditText min,max,seed,search; CheckBox[] checks; TextView status; Button start,stop,refresh,export;
    android.content.SharedPreferences prefs;
    boolean running=false, awaiting=false, resumed=false; long deadline, masterSeed; Planner planner; App current; int mask,lo,hi,profile; int batches; File log;
    static class App {final String pkg,label;final ComponentName component;App(String p,String l,ComponentName c){pkg=p;label=l;component=c;}}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);prefs=getSharedPreferences("config",MODE_PRIVATE);excluded.addAll(prefs.getStringSet("excluded",new HashSet<>(Arrays.asList("com.google.android.youtube","com.google.android.calculator","com.android.calculator2","com.google.android.deskclock","com.android.deskclock"))));log=new File(getFilesDir(),"last-run.csv");build();scan();}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void add(View v){root.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    TextView label(String t){TextView v=new TextView(this);v.setText(t);v.setTextSize(15);v.setPadding(0,dp(8),0,dp(4));add(v);return v;}
    Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());add(b);return b;}
    EditText number(String value,boolean signed){EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|(signed?android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:0));e.setText(value);add(e);return e;}
    Spinner spin(String[] values,int chosen){Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);s.setAdapter(a);s.setSelection(chosen);add(s);return s;}
    void build(){ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(16),dp(20),dp(24));scroll.addView(root);setContentView(scroll);
        TextView title=label("RandomFlow / UI テスト");title.setTextSize(27);
        label("許可済みテストアプリのみ実行。一般アプリは対象外です。");
        status=label("待機中");label("除外アプリ（プルダウンから追加）");search=new EditText(this);search.setSingleLine(true);search.setHint("アプリ名・パッケージ名で検索");add(search);chooser=spin(new String[]{"選択してください"},0);
        chips=new LinearLayout(this);chips.setOrientation(1);add(chips);
        refresh=button("アプリ一覧を更新",this::scan);
        label("テストモード");mode=spin(new String[]{"通常利用シナリオ","ランダム探索","連続操作"},Math.max(0,Math.min(2,prefs.getInt("profile",0))));
        label("最短待機秒");min=number(prefs.getString("min","2"),false);label("最長待機秒");max=number(prefs.getString("max","15"),false);
        label("最大実行時間");duration=spin(new String[]{"10分","30分","1時間","3時間","6時間"},Math.max(0,Math.min(4,prefs.getInt("duration",1))));
        label("乱数シード（空欄で自動生成）");seed=number("",true);label("操作種別");String[] names={"タップ","スワイプ","スクロール","戻る","アプリ切替"};checks=new CheckBox[5];int stored=prefs.getInt("mask",31);
        for(int i=0;i<5;i++){checks[i]=new CheckBox(this);checks[i].setText(names[i]);checks[i].setChecked((stored&(1<<i))!=0);add(checks[i]);}
        button("設定を保存",this::save);start=button("テスト開始",this::begin);stop=button("停止",()->end("ユーザー停止"));stop.setEnabled(false);export=button("CSVログを保存",this::shareLog);export.setEnabled(log.exists());search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){if(!running)renderExcluded();}public void afterTextChanged(android.text.Editable e){}});
    }
    void save(){int m=0;for(int i=0;i<5;i++)if(checks[i].isChecked())m|=1<<i;prefs.edit().putStringSet("excluded",new HashSet<>(excluded)).putInt("profile",mode.getSelectedItemPosition()).putInt("duration",duration.getSelectedItemPosition()).putString("min",min.getText().toString()).putString("max",max.getText().toString()).putInt("mask",m).apply();}
    void scan(){if(running)return;PackageManager pm=getPackageManager();installed.clear();approved.clear();Map<String,App> all=new TreeMap<>();Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo r:pm.queryIntentActivities(launch,0)){String p=r.activityInfo.packageName;if(!p.equals(getPackageName()))all.put(p,new App(p,r.loadLabel(pm).toString(),null));}
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(ACTION),PackageManager.MATCH_DEFAULT_ONLY)){
            ActivityInfo a=r.activityInfo;String p=a.packageName;
            if(p.equals(getPackageName())||!a.exported||!PERMISSION.equals(a.permission)||pm.checkSignatures(getPackageName(),p)!=PackageManager.SIGNATURE_MATCH||(a.applicationInfo.flags&ApplicationInfo.FLAG_DEBUGGABLE)==0)continue;
            App app=new App(p,r.loadLabel(pm).toString(),new ComponentName(p,a.name));all.put(p,app);approved.add(app);
        }
        installed.addAll(all.values());Comparator<App> order=Comparator.comparing((App a)->a.label).thenComparing(a->a.pkg);installed.sort(order);approved.sort(order);renderExcluded();status.setText("待機中 / 許可済み対象: "+eligible().size()+" 件");
    }
    List<App> eligible(){List<App> list=new ArrayList<>();for(App a:approved)if(!excluded.contains(a.pkg))list.add(a);return list;}
    void renderExcluded(){chooser.setOnItemSelectedListener(null);List<App> available=new ArrayList<>();List<String> labels=new ArrayList<>();labels.add("除外するアプリを選択");String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);for(App a:installed)if(!excluded.contains(a.pkg)&&(a.label.toLowerCase(Locale.ROOT).contains(q)||a.pkg.toLowerCase(Locale.ROOT).contains(q))){available.add(a);labels.add(a.label+" ("+a.pkg+")");}chooser.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));chooser.setSelection(0);chooser.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int i,long id){if(i>0&&i<=available.size()&&!running){excluded.add(available.get(i-1).pkg);save();renderExcluded();status.setText("許可済み対象: "+eligible().size()+" 件");}}});chips.removeAllViews();List<String> ids=new ArrayList<>(excluded);Collections.sort(ids);for(String p:ids){String name=p;for(App a:installed)if(a.pkg.equals(p)){name=a.label;break;}Button b=new Button(this);b.setText(name+" × 解除");b.setAllCaps(false);b.setOnClickListener(v->{if(!running){excluded.remove(p);save();renderExcluded();status.setText("許可済み対象: "+eligible().size()+" 件");}});chips.addView(b);}}
    void begin(){if(running)return;scan();if(eligible().isEmpty()){status.setText("許可済みデモアプリをインストールするか除外を解除してください");return;}
        try{lo=Integer.parseInt(min.getText().toString());hi=Integer.parseInt(max.getText().toString());new Planner(0).waitMillis(lo,hi);String s=seed.getText().toString().trim();masterSeed=s.isEmpty()?new java.security.SecureRandom().nextLong():Long.parseLong(s);}catch(Exception e){status.setText("待機は1〜120秒、最短≦最長。シードは整数です。");return;}
        mask=0;for(int i=0;i<5;i++)if(checks[i].isChecked())mask|=1<<i;if((mask&Planner.LOCAL)==0){status.setText("操作種別を1つ以上選択してください");return;}
        save();profile=mode.getSelectedItemPosition();int[] minutes={10,30,60,180,360};deadline=SystemClock.elapsedRealtime()+minutes[duration.getSelectedItemPosition()]*60000L;planner=new Planner(masterSeed);current=null;batches=0;
        try{try(FileOutputStream f=new FileOutputStream(log,false)){f.write("master_seed,batch_seed,package,step,action,detail\n".getBytes(StandardCharsets.UTF_8));}}catch(IOException e){status.setText("ログ初期化失敗");return;}
        running=true;awaiting=false;setRunning(true);next();
    }
    void setRunning(boolean b){start.setEnabled(!b);stop.setEnabled(b);chooser.setEnabled(!b);search.setEnabled(!b);refresh.setEnabled(!b);export.setEnabled(!b&&log.exists());mode.setEnabled(!b);duration.setEnabled(!b);min.setEnabled(!b);max.setEnabled(!b);seed.setEnabled(!b);for(CheckBox c:checks)c.setEnabled(!b);}
    void next(){if(!running||awaiting||!resumed)return;if(SystemClock.elapsedRealtime()>=deadline){end("時間終了");return;}List<App> list=eligible();if(list.isEmpty()){end("対象なし");return;}
        if(current==null||(mask&Planner.SWITCH)!=0){if(list.size()>1&&current!=null){String prev=current.pkg;list.removeIf(a->a.pkg.equals(prev));}current=list.get(planner.index(list.size()));}
        long batchSeed=planner.nextSeed();int steps=profile==2?20:profile==1?10:6;status.setText("実行中: "+current.label+" / バッチ "+(++batches));
        Intent i=new Intent(ACTION).setComponent(current.component);i.putExtra("master",masterSeed).putExtra("seed",batchSeed).putExtra("mask",mask&Planner.LOCAL).putExtra("min",lo).putExtra("max",hi).putExtra("profile",profile).putExtra("steps",steps).putExtra("deadline",deadline);
        try{awaiting=true;startActivityForResult(i,REQUEST);}catch(RuntimeException e){awaiting=false;end("起動失敗: "+current.pkg);}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==43){if(result==RESULT_OK&&data!=null&&data.getData()!=null){try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new IOException();java.nio.file.Files.copy(log.toPath(),out);status.setText("CSV保存完了");}catch(IOException e){status.setText("CSV保存失敗");}}return;}if(request!=REQUEST||!running)return;awaiting=false;String rows=data==null?null:data.getStringExtra("rows");if(rows!=null){try(FileOutputStream f=new FileOutputStream(log,true)){f.write(rows.getBytes(StandardCharsets.UTF_8));}catch(IOException e){end("ログ保存失敗");return;}}if(result!=RESULT_OK){end("停止・画面離脱・中断");return;}if(resumed)handler.postDelayed(this::next,300);}
    void end(String why){running=false;awaiting=false;handler.removeCallbacksAndMessages(null);setRunning(false);status.setText(why+" / バッチ "+batches+" / seed "+masterSeed);}
    @Override protected void onResume(){super.onResume();resumed=true;if(running&&!awaiting){handler.removeCallbacksAndMessages(null);handler.postDelayed(this::next,300);}}
    @Override protected void onPause(){resumed=false;super.onPause();handler.removeCallbacksAndMessages(null);if(running&&!awaiting)end("画面離脱で停止");}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
    void shareLog(){if(!log.exists())return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"randomflow-last-run.csv");startActivityForResult(i,43);}
}
