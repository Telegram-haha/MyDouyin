package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

/** Simple TV app shelf and user-controlled APK catalogue. */
public class AppCenterActivity extends Activity {
  private final String catalogUrl="https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-platform-foundation/MantingDrama/catalog/apps.json";
  private LinearLayout root, list;
  private final int bg=Color.rgb(7,16,31), panel=Color.rgb(18,37,66), fg=Color.rgb(244,247,255), muted=Color.rgb(155,174,201);
  private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
  private TextView text(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(fg);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
  @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);build();loadRemote();}
  private void build(){
    root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(14),dp(22),dp(14));root.setBackgroundColor(bg);
    LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
    TextView title=text("软件盒子",25,true);top.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));
    addButton(top,"添加 APK 链接",()->addUrl());addButton(top,"刷新",()->loadRemote());root.addView(top);
    TextView hint=text("已安装的软件可直接打开；软件仓库由你决定装什么。安装前请确认来源可信。",13,false);hint.setTextColor(muted);root.addView(hint);
    ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    setContentView(root);renderInstalled();
  }
  private void addButton(LinearLayout row,String label,Runnable action){TextView b=text(label,13,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),0,dp(12),0);b.setBackgroundColor(panel);b.setFocusable(true);b.setOnClickListener(v->action.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.leftMargin=dp(8);row.addView(b,p);}
  private void section(String title){TextView h=text(title,18,true);h.setPadding(dp(4),dp(16),0,dp(8));list.addView(h);}
  private void row(String title,String sub,String action,Runnable click){LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(14),dp(8),dp(14),dp(8));card.setBackgroundColor(panel);LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);copy.addView(text(title,16,true));TextView detail=text(sub,11,false);detail.setTextColor(muted);copy.addView(detail);card.addView(copy,new LinearLayout.LayoutParams(0,dp(54),1));TextView b=text(action,13,true);b.setGravity(Gravity.CENTER);card.addView(b,new LinearLayout.LayoutParams(dp(90),dp(42)));card.setFocusable(true);card.setOnClickListener(v->click.run());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(7);list.addView(card,p);}
  private void renderInstalled(){
    list.removeAllViews();section("已安装 · 点击即可打开");
    PackageManager pm=getPackageManager();Intent query=new Intent(Intent.ACTION_MAIN,null);query.addCategory(Intent.CATEGORY_LAUNCHER);
    ArrayList<ResolveInfo> apps=new ArrayList<>(pm.queryIntentActivities(query,0));
    Collections.sort(apps,(a,b)->String.valueOf(a.loadLabel(pm)).compareToIgnoreCase(String.valueOf(b.loadLabel(pm))));
    for(ResolveInfo info:apps){String name=String.valueOf(info.loadLabel(pm));String pkg=info.activityInfo.packageName;
      if(pkg.equals(getPackageName()))continue;
      row(name,pkg,"打开",()->{Intent launch=pm.getLaunchIntentForPackage(pkg);if(launch!=null)startActivity(launch);});
    }
    if(apps.size()<=1)row("暂未发现其他应用","安装的软件会自动出现在这里","刷新",()->renderInstalled());
  }
  private void loadRemote(){
    new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(catalogUrl).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"));StringBuilder s=new StringBuilder();String line;while((line=r.readLine())!=null)s.append(line);r.close();JSONArray a=new JSONObject(s.toString()).optJSONArray("apps");runOnUiThread(()->renderRemote(a==null?new JSONArray():a));}catch(Exception e){runOnUiThread(()->{if(list!=null)renderRemote(new JSONArray());});}}).start();
  }
  private void renderRemote(JSONArray apps){
    // Keep the installed-app shelf; append the remotely managed catalogue.
    section("软件仓库 · 可由管理员调整");
    if(apps.length()==0)row("仓库暂时为空","可先用“添加 APK 链接”，以后由管理后台统一维护","添加",()->addUrl());
    for(int i=0;i<apps.length();i++){JSONObject a=apps.optJSONObject(i);if(a==null)continue;String name=a.optString("name","未命名应用"),desc=a.optString("description",""),url=a.optString("apkUrl","");
      if(!url.startsWith("https://"))continue;
      row(name,desc,"安装",()->installUrl(name,url));
    }
    JSONArray local=getLocal();if(local.length()>0){section("我添加的链接");for(int i=0;i<local.length();i++){JSONObject a=local.optJSONObject(i);if(a==null)continue;String name=a.optString("name"),url=a.optString("url");row(name,url,"安装",()->installUrl(name,url));}}
  }
  private void addUrl(){
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);EditText name=new EditText(this);name.setSingleLine(true);name.setHint("软件名称");EditText url=new EditText(this);url.setSingleLine(true);url.setHint("HTTPS APK 下载链接");box.addView(name);box.addView(url);
    new AlertDialog.Builder(this).setTitle("添加软件").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{String n=name.getText().toString().trim(),u=url.getText().toString().trim();if(n.isEmpty()||!u.startsWith("https://")){new AlertDialog.Builder(this).setMessage("请填写名称和 HTTPS 链接。").setPositiveButton("知道了",null).show();return;}JSONArray a=getLocal();try{JSONObject o=new JSONObject();o.put("name",n);o.put("url",u);a.put(o);getPreferences(0).edit().putString("local_apps",a.toString()).apply();renderInstalled();loadRemote();}catch(Exception ignored){}}).show();
  }
  private JSONArray getLocal(){try{return new JSONArray(getPreferences(0).getString("local_apps","[]"));}catch(Exception e){return new JSONArray();}}
  private void installUrl(String name,String url){
    new AlertDialog.Builder(this).setTitle("安装 "+name).setMessage("即将打开 HTTPS 下载地址。下载后 Android 会显示系统安装确认页。请核对应用名称、来源和权限；本应用不会静默安装软件。").setNegativeButton("取消",null).setPositiveButton("继续",(d,w)->{try{Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));startActivity(i);}catch(Exception e){new AlertDialog.Builder(this).setMessage("无法打开下载链接。").setPositiveButton("知道了",null).show();}}).show();
  }
}
