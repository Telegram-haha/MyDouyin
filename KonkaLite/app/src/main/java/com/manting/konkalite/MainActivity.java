package com.manting.konkalite;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
  LinearLayout root, apps;
  int bg=Color.rgb(17,25,39), fg=Color.WHITE, muted=Color.rgb(174,190,209);
  static final String UPDATE_JSON="https://raw.githubusercontent.com/Telegram-haha/MyDouyin/konka-lite-launcher/KonkaLite/update.json";
  static final String APK_URL="https://github.com/Telegram-haha/MyDouyin/releases/latest/download/康佳轻量桌面.apk";
  String lastReport="";
  public void onCreate(Bundle b){ super.onCreate(b); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); build(); checkUpdate(false); }
  TextView text(String s,int size,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(fg); if(bold)t.setTypeface(null,Typeface.BOLD); return t; }
  void build(){
    root=new LinearLayout(this); root.setOrientation(1); root.setPadding(36,24,36,20); root.setBackgroundColor(bg);
    root.addView(text("康佳轻量桌面",28,true));
    TextView sub=text("简洁 · 快速 · 少打扰",14,false); sub.setTextColor(muted); root.addView(sub);
    LinearLayout row=new LinearLayout(this); row.setOrientation(0);
    addTile(row,"全部应用",()->showApps()); addTile(row,"系统设置",()->openSettings()); addTile(row,"硬件检测",()->hardware());
    root.addView(row);
    LinearLayout row2=new LinearLayout(this); row2.setOrientation(0);
    addTile(row2,"检查更新",()->checkUpdate(true)); addTile(row2,"导出检测报告",()->exportReport());
    root.addView(row2);
    TextView label=text("已安装应用",20,true); label.setPadding(0,12,0,8); root.addView(label);
    ScrollView sc=new ScrollView(this); apps=new LinearLayout(this); apps.setOrientation(1); sc.addView(apps); root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    setContentView(root); showApps();
  }
  void addTile(LinearLayout row,String name,Runnable run){ Button b=new Button(this); b.setText(name); b.setTextSize(15); b.setAllCaps(false); b.setOnClickListener(v->run.run()); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,76,1); p.setMargins(5,12,5,8); row.addView(b,p); }
  void showApps(){
    apps.removeAllViews(); PackageManager pm=getPackageManager(); Intent q=new Intent(Intent.ACTION_MAIN); q.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    List<ResolveInfo> list=pm.queryIntentActivities(q,0);
    if(list.isEmpty()){ q.removeCategory(Intent.CATEGORY_LEANBACK_LAUNCHER); q.addCategory(Intent.CATEGORY_LAUNCHER); list=pm.queryIntentActivities(q,0); }
    Collections.sort(list,(a,b)->String.CASE_INSENSITIVE_ORDER.compare(a.loadLabel(pm).toString(),b.loadLabel(pm).toString()));
    for(ResolveInfo r:list){ String pkg=r.activityInfo.packageName; if(pkg.equals(getPackageName()))continue; Button item=new Button(this); item.setAllCaps(false); item.setText(r.loadLabel(pm)); item.setTextSize(16); item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START); item.setOnClickListener(v->{ Intent i=pm.getLaunchIntentForPackage(pkg); if(i!=null)startActivity(i); }); apps.addView(item,new LinearLayout.LayoutParams(-1,62)); }
  }
  void openSettings(){ try{startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}catch(Exception e){toast("无法打开系统设置");} }
  String collectReport(){
    StringBuilder s=new StringBuilder();
    s.append("康佳设备硬件检测报告\n检测时间：").append(new Date()).append("\n");
    s.append("品牌：").append(Build.BRAND).append("\n制造商：").append(Build.MANUFACTURER).append("\n型号：").append(Build.MODEL).append("\n设备：").append(Build.DEVICE).append("\n产品：").append(Build.PRODUCT).append("\n");
    s.append("Android：").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append("\n构建指纹：").append(Build.FINGERPRINT).append("\n安全补丁：").append(Build.VERSION.SECURITY_PATCH).append("\n");
    s.append("CPU ABI：").append(Arrays.toString(Build.SUPPORTED_ABIS)).append("\n处理器核心：").append(Runtime.getRuntime().availableProcessors()).append("\n");
    ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo(); ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
    s.append("总内存：").append(m.totalMem/1048576).append(" MB\n可用内存：").append(m.availMem/1048576).append(" MB\n");
    try{StatFs f=new StatFs(Environment.getDataDirectory().getPath());s.append("DATA分区总量：").append(f.getTotalBytes()/1048576).append(" MB\nDATA分区可用：").append(f.getAvailableBytes()/1048576).append(" MB\n");}catch(Exception e){s.append("存储：读取受限\n");}
    try{Display d=getWindowManager().getDefaultDisplay();DisplayMetrics dm=new DisplayMetrics();d.getRealMetrics(dm);s.append("屏幕分辨率：").append(dm.widthPixels).append(" × ").append(dm.heightPixels).append("\n刷新率：").append(d.getRefreshRate()).append(" Hz\n");}catch(Exception e){s.append("显示参数：读取受限\n");}
    s.append("GPU型号/渲染器：当前版本未能可靠读取，需图形接口检测\n投影光学参数：系统未开放读取接口或权限受限\n");
    return s.toString();
  }
  void hardware(){ lastReport=collectReport(); new AlertDialog.Builder(this).setTitle("设备硬件检测中心").setMessage(lastReport).setPositiveButton("导出报告",(d,w)->exportReport()).setNegativeButton("关闭",null).show(); }
  void exportReport(){ if(lastReport.isEmpty())lastReport=collectReport(); Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_SUBJECT,"康佳设备硬件检测报告");i.putExtra(Intent.EXTRA_TEXT,lastReport);startActivity(Intent.createChooser(i,"导出检测报告")); }
  void checkUpdate(boolean manual){
    new Thread(()->{try{
      HttpURLConnection c=(HttpURLConnection)new URL(UPDATE_JSON).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setRequestProperty("User-Agent","KonkaLite-Updater");InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[2048];int n;while((n=in.read(buf))>0)out.write(buf,0,n);c.disconnect();
      JSONObject j=new JSONObject(new String(out.toByteArray(),"UTF-8"));int latest=j.optInt("versionCode",1);String name=j.optString("versionName","");String notes=j.optString("notes","包含稳定性与硬件检测改进");
      int current=getPackageManager().getPackageInfo(getPackageName(),0).versionCode;
      runOnUiThread(()->{if(latest>current){new AlertDialog.Builder(this).setTitle("发现新版本 "+name).setMessage(notes+"\n\n是否前往下载并安装？").setPositiveButton("立即更新",(d,w)->downloadUpdate()).setNegativeButton("稍后",null).show();}else if(manual)toast("当前已是最新版本");});
    }catch(Exception e){if(manual)runOnUiThread(()->toast("暂时无法检查更新，请检查网络"));}}).start();
  }
  void downloadUpdate(){
    toast("正在下载更新…");
    new Thread(()->{File apk=null;try{
      HttpURLConnection c=(HttpURLConnection)new URL(APK_URL).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","KonkaLite-Updater");InputStream in=c.getInputStream();apk=new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),"konka-lite-update.apk");FileOutputStream out=new FileOutputStream(apk);byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.close();in.close();c.disconnect();
      File f=apk;runOnUiThread(()->installApk(f));
    }catch(Exception e){runOnUiThread(()->toast("下载失败，请稍后重试"));}}).start();
  }
  void installApk(File f){try{Uri u=FileProvider.getUriForFile(this,getPackageName()+".provider",f);Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(u,"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);}catch(Exception e){toast("无法启动安装程序，请检查允许安装未知应用权限");}}
  void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
