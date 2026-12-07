package dev.randomflow.fixture;

import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.view.View;
import android.widget.*;
import dev.randomflow.engine.Planner;
import java.util.*;

public class DemoActivity extends Activity {
    final Handler handler=new Handler(Looper.getMainLooper());
    final StringBuilder rows=new StringBuilder();
    Planner planner; long master,seed,deadline; int mask,min,max,steps,step,page,profile; boolean active=false, finished=false;
    TextView indicator,heading; ViewFlipper pages; ScrollView scroll; List<Button> buttons=new ArrayList<>();
    @Override public void onCreate(Bundle saved){super.onCreate(saved);Intent i=getIntent();if(saved!=null||!"dev.randomflow.RUN_TEST".equals(i.getAction())){finish();return;}master=i.getLongExtra("master",0);seed=i.getLongExtra("seed",0);deadline=i.getLongExtra("deadline",0);mask=i.getIntExtra("mask",0)&Planner.LOCAL;min=i.getIntExtra("min",2);max=i.getIntExtra("max",15);steps=i.getIntExtra("steps",6);profile=i.getIntExtra("profile",0);long now=SystemClock.elapsedRealtime();if(mask==0||min<1||max<min||max>120||steps<1||steps>20||deadline<=now||deadline-now>21600000L){finish();return;}planner=new Planner(seed);build();active=true;handler.postDelayed(this::tick,500);}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void build(){LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(12),dp(18),dp(18));setContentView(root);TextView title=new TextView(this);title.setTextSize(24);title.setText(getApplicationInfo().loadLabel(getPackageManager())+" / テスト専用");root.addView(title);Button stop=new Button(this);stop.setText("全テスト停止");stop.setOnClickListener(v->complete(false));root.addView(stop);indicator=new TextView(this);root.addView(indicator);pages=new ViewFlipper(this);root.addView(pages,new LinearLayout.LayoutParams(-1,0,1));for(int n=0;n<3;n++){LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);TextView h=new TextView(this);h.setTextSize(21);h.setText(new String[]{"ホーム","一覧","詳細"}[n]);panel.addView(h);ScrollView sv=new ScrollView(this);LinearLayout content=new LinearLayout(this);content.setOrientation(1);for(int j=0;j<18;j++){final int item=j;Button b=new Button(this);b.setText("サンプル項目 "+(j+1));b.setOnClickListener(v->{b.setSelected(!b.isSelected());b.setText("サンプル項目 "+(item+1)+(b.isSelected()?" / 選択済み":""));});content.addView(b);}sv.addView(content);panel.addView(sv,new LinearLayout.LayoutParams(-1,0,1));pages.addView(panel);}updatePage();}
    void updatePage(){pages.setDisplayedChild(page);LinearLayout panel=(LinearLayout)pages.getCurrentView();scroll=(ScrollView)panel.getChildAt(1);LinearLayout content=(LinearLayout)scroll.getChildAt(0);buttons.clear();for(int j=0;j<content.getChildCount();j++)buttons.add((Button)content.getChildAt(j));}
    void tick(){if(!active)return;if(SystemClock.elapsedRealtime()>=deadline||step>=steps){complete(true);return;}int a=planner.action(mask);String detail="";switch(a){case Planner.TAP:List<Button> visible=new ArrayList<>();for(Button b:buttons)if(b.getBottom()>scroll.getScrollY()&&b.getTop()<scroll.getScrollY()+scroll.getHeight())visible.add(b);if(!visible.isEmpty()){Button b=visible.get(planner.index(visible.size()));b.performClick();detail="page="+page+";item="+buttons.indexOf(b);}else detail="no_visible_item";break;case Planner.SWIPE: int direction=planner.index(2)==0?-1:1;page=(page+3+direction)%3;updatePage();detail="page="+page;break;case Planner.SCROLL:int delta=(planner.index(2)==0?-1:1)*(dp(80)+planner.index(dp(450)));scroll.smoothScrollBy(0,delta);detail="delta="+delta;break;case Planner.BACK:page=0;updatePage();detail="page=0";break;}
        step++;rows.append(master).append(',').append(seed).append(',').append(getPackageName()).append(',').append(step).append(',').append(Planner.name(a)).append(',').append(detail).append('\n');indicator.setText("ステップ "+step+" / "+steps+" : "+Planner.name(a));long wait=planner.waitMillis(min,max);handler.postDelayed(this::tick,Math.max(1,Math.min(wait,deadline-SystemClock.elapsedRealtime())));}
    void complete(boolean ok){if(finished)return;finished=true;active=false;handler.removeCallbacksAndMessages(null);setResult(ok?RESULT_OK:RESULT_CANCELED,new Intent().putExtra("rows",rows.toString()));finish();}
    @Override public void onBackPressed(){complete(false);}
    @Override protected void onPause(){super.onPause();if(active)complete(false);}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
}
