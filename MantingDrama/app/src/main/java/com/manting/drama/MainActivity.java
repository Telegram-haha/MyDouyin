package com.manting.drama;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
  LinearLayout root,content; EditText search; String category="精选";
  final String[] cats={"精选","TVB剧集","ATV经典","港产电影","警匪刑侦","家族伦理","喜剧","年代剧","我的收藏"};
  int bg=Color.rgb(15,22,35),fg=Color.WHITE,muted=Color.rgb(177,190,208),accent=Color.rgb(36,116,190);
  TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(fg);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
  public void onCreate(Bundle b){super.onCreate(b);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);build();}
  void build(){
    root=new LinearLayout(this);root.setOrientation(1);root.setPadding(32,22,32,20);root.setBackgroundColor(bg);
    TextView title=label("漫庭专享港剧",30,true);root.addView(title);
    TextView sub=label("港剧 · 经典港片 · TVB · ATV",14,false);sub.setTextColor(muted);root.addView(sub);
    search=new EditText(this);search.setSingleLine(true);search.setTextColor(fg);search.setHintTextColor(muted);search.setHint("搜索剧名、演员或关键词");search.setPadding(16,4,16,4);search.setBackgroundColor(Color.rgb(35,48,67));root.addView(search,new LinearLayout.LayoutParams(-1,54));
    HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(0);
    for(String c:cats){Button b=new Button(this);b.setText(c);b.setAllCaps(false);b.setTextSize(14);b.setOnClickListener(v->{category=c;render();});tabs.addView(b);}
    hs.addView(tabs);root.addView(hs);
    content=new LinearLayout(this);content.setOrientation(1);ScrollView sc=new ScrollView(this);sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    search.setOnEditorActionListener((v,a,e)->{String q=search.getText().toString().trim();showMessage(q.isEmpty()?"请输入搜索内容":"当前尚未接入影视目录，无法搜索“"+q+"”");return true;});
    setContentView(root);render();
  }
  void render(){
    content.removeAllViews();TextView h=label(category,23,true);h.setPadding(0,22,0,12);content.addView(h);
    TextView note=label("应用界面已就绪。要显示真实片单、详情和播放内容，还需要接入合法授权的影视目录/API；目前没有内置或伪造播放地址。",16,false);note.setTextColor(muted);note.setPadding(0,8,0,22);content.addView(note);
    Button cfg=new Button(this);cfg.setText("内容源设置");cfg.setAllCaps(false);cfg.setOnClickListener(v->sourceSettings());content.addView(cfg);
    Button about=new Button(this);about.setText("关于本应用");about.setAllCaps(false);about.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("漫庭专享港剧").setMessage("独立 Android TV 应用。片单和播放功能需配置经授权的内容服务。").setPositiveButton("知道了",null).show());content.addView(about);
  }
  void showMessage(String s){new AlertDialog.Builder(this).setMessage(s).setPositiveButton("确定",null).show();}
  void sourceSettings(){
    EditText e=new EditText(this);e.setSingleLine(true);e.setHint("粘贴经授权的目录/API 地址");e.setText(getPreferences(0).getString("source",""));
    new AlertDialog.Builder(this).setTitle("内容源设置").setMessage("目前版本仅保存地址，尚未接入目录解析和播放模块。").setView(e).setNegativeButton("取消",null).setPositiveButton("保存", (d,w)->{getPreferences(0).edit().putString("source",e.getText().toString().trim()).apply();showMessage("地址已保存；当前版本尚不能据此加载片单。");}).show();
  }
}
