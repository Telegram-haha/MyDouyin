package com.manting.konkalite;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
  LinearLayout root, apps;
  int bg=Color.rgb(17,25,39), panel=Color.rgb(31,43,61), fg=Color.WHITE, muted=Color.rgb(174,190,209);
  public void onCreate(Bundle b){ super.onCreate(b); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); build(); }
  TextView text(String s,int size,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(fg); if(bold)t.setTypeface(null,Typeface.BOLD); return t; }
  void build(){
    root=new LinearLayout(this); root.setOrientation(1); root.setPadding(36,24,36,20); root.setBackgroundColor(bg);
    TextView title=text("康佳轻量桌面",28,true); root.addView(title);
    TextView sub=text("简洁 · 快速 · 少打扰",14,false); sub.setTextColor(muted); root.addView(sub);
    LinearLayout row=new LinearLayout(this); row.setOrientation(0);
    addTile(row,"全部应用",()->showApps()); addTile(row,"系统设置",()->openSettings()); addTile(row,"硬件检测",()->hardware());
    root.addView(row);
    TextView label=text("已安装应用",20,true); label.setPadding(0,20,0,8); root.addView(label);
    ScrollView sc=new ScrollView(this); apps=new LinearLayout(this); apps.setOrientation(1); sc.addView(apps); root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    setContentView(root); showApps();
  }
  void addTile(LinearLayout row,String name,Runnable run){ Button b=new Button(this); b.setText(name); b.setTextSize(17); b.setAllCaps(false); b.setOnClickListener(v->run.run()); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,84,1); p.setMargins(6,18,6,10); row.addView(b,p); }
  void showApps(){
    apps.removeAllViews(); PackageManager pm=getPackageManager(); Intent q=new Intent(Intent.ACTION_MAIN); q.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    List<ResolveInfo> list=pm.queryIntentActivities(q,0);
    if(list.isEmpty()){ q.removeCategory(Intent.CATEGORY_LEANBACK_LAUNCHER); q.addCategory(Intent.CATEGORY_LAUNCHER); list=pm.queryIntentActivities(q,0); }
    Collections.sort(list,(a,b)->String.CASE_INSENSITIVE_ORDER.compare(a.loadLabel(pm).toString(),b.loadLabel(pm).toString()));
    for(ResolveInfo r:list){ String pkg=r.activityInfo.packageName; if(pkg.equals(getPackageName()))continue; Button item=new Button(this); item.setAllCaps(false); item.setText(r.loadLabel(pm)); item.setTextSize(16); item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START); item.setOnClickListener(v->{ Intent i=pm.getLaunchIntentForPackage(pkg); if(i!=null)startActivity(i); }); apps.addView(item,new LinearLayout.LayoutParams(-1,64)); }
  }
  void openSettings(){ try{startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}catch(Exception e){toast("无法打开系统设置");} }
  void hardware(){
    String s="设备："+Build.BRAND+" "+Build.MODEL+"\nAndroid："+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\nCPU ABI："+Arrays.toString(Build.SUPPORTED_ABIS)+"\nCPU 核心："+Runtime.getRuntime().availableProcessors();
    ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo(); ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
    s+="\n总内存："+(m.totalMem/1048576)+" MB\n可用内存："+(m.availMem/1048576)+" MB";
    try{android.os.StatFs f=new android.os.StatFs(Environment.getDataDirectory().getPath()); s+="\n内部存储："+(f.getTotalBytes()/1073741824.0)+" GB\n可用："+(f.getAvailableBytes()/1073741824.0)+" GB";}catch(Exception ignored){}
    new AlertDialog.Builder(this).setTitle("设备硬件信息").setMessage(s+"\n\n部分 GPU/投影参数受系统权限限制，可能无法读取。").setPositiveButton("关闭",null).show();
  }
  void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
