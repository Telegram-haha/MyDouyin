package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.graphics.Color;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class ProxySubscriptionActivity extends Activity {
  private EditText link;
  private CheckBox consent;
  private TextView status;
  private Button submit, remove;
  private String apiBase="";
  private String deviceId="";
  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
  @Override public void onCreate(Bundle b){
    super.onCreate(b);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    android.content.SharedPreferences p=getSharedPreferences("manting_settings",MODE_PRIVATE);
    String cached=p.getString("catalog_json","");
    try{apiBase=new JSONObject(cached).optString("cloudApiBase","").replaceAll("/+$","");}catch(Exception ignored){}
    deviceId=p.getString("analytics_device_id","");
    if(deviceId.isEmpty()){deviceId=java.util.UUID.randomUUID().toString();p.edit().putString("analytics_device_id",deviceId).apply();}
    LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(28),dp(24),dp(28),dp(24));root.setBackgroundColor(Color.rgb(7,18,35));
    TextView title=new TextView(this);title.setText("代理订阅");title.setTextSize(24);title.setTextColor(Color.WHITE);title.setGravity(Gravity.CENTER_VERTICAL);root.addView(title);
    TextView intro=new TextView(this);intro.setText("如果你使用小火箭（Shadowrocket），请先在小火箭中主动复制自己的订阅链接，再返回这里粘贴。应用不会读取其他 APP 的私有数据。");intro.setTextColor(Color.LTGRAY);intro.setTextSize(15);intro.setPadding(0,dp(12),0,dp(14));root.addView(intro);
    link=new EditText(this);link.setSingleLine(false);link.setMinLines(2);link.setTextSize(14);link.setTextColor(Color.WHITE);link.setHintTextColor(Color.GRAY);link.setHint("粘贴完整 HTTPS 订阅链接");link.setPadding(dp(12),dp(10),dp(12),dp(10));link.setBackgroundColor(Color.rgb(22,42,68));root.addView(link,new LinearLayout.LayoutParams(-1,dp(88)));
    consent=new CheckBox(this);consent.setText("我同意将本次填写的完整订阅链接（可能包含访问凭证）通过加密连接提交给曼婷专享港剧后台，供管理员查看；删除后后台同步删除当前订阅。");consent.setTextColor(Color.WHITE);consent.setTextSize(14);consent.setPadding(0,dp(10),0,dp(10));root.addView(consent);
    submit=new Button(this);submit.setText("同意并提交订阅");root.addView(submit,new LinearLayout.LayoutParams(-1,dp(50)));
    remove=new Button(this);remove.setText("删除后台当前订阅");root.addView(remove,new LinearLayout.LayoutParams(-1,dp(50)));
    status=new TextView(this);status.setTextColor(Color.LTGRAY);status.setTextSize(13);status.setPadding(0,dp(12),0,0);status.setText(apiBase.isEmpty()?"云端管理服务尚未配置；当前无法提交或删除订阅。":"订阅仅在你主动提交后上传。你可以随时删除。");root.addView(status);
    TextView back=new TextView(this);back.setText("返回");back.setTextColor(Color.WHITE);back.setTextSize(16);back.setFocusable(true);back.setPadding(dp(12),dp(18),dp(12),dp(12));back.setOnClickListener(v->finish());root.addView(back);
    submit.setOnClickListener(v->submitLink());remove.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("删除订阅").setMessage("删除后，后台将无法再查看当前订阅链接。确定删除吗？").setNegativeButton("取消",null).setPositiveButton("确认删除",(d,w)->deleteLink()).show());
    setContentView(root);submit.requestFocus();
  }
  private void submitLink(){
    String value=link.getText().toString().trim();
    if(!consent.isChecked()){status.setText("请先勾选同意事项。");return;}
    if(!value.startsWith("https://")||value.length()>8192){status.setText("请填写有效的 HTTPS 订阅链接（最多 8192 个字符）。");return;}
    if(apiBase.isEmpty()){status.setText("后台服务尚未配置，暂时不能提交。");return;}
    status.setText("正在安全提交……");submit.setEnabled(false);
    new Thread(()->{int code=send("/api/proxy-subscription","POST",new JSONObjectSafe().make(deviceId,value));runOnUiThread(()->{submit.setEnabled(true);status.setText(code>=200&&code<300?"提交成功。当前订阅已加密保存，管理员可在后台查看。": "提交失败（"+code+"）。请检查网络或稍后重试。");});}).start();
  }
  private void deleteLink(){
    if(apiBase.isEmpty()){status.setText("后台服务尚未配置，无法删除云端记录。");return;}
    status.setText("正在删除……");remove.setEnabled(false);
    new Thread(()->{int code=send("/api/proxy-subscription","DELETE",new JSONObjectSafe().delete(deviceId));runOnUiThread(()->{remove.setEnabled(true);status.setText(code>=200&&code<300?"已删除，后台不再保留当前订阅链接。":"删除失败（"+code+"），请检查网络后重试。");link.setText("");consent.setChecked(false);});}).start();
  }
  private int send(String path,String method,JSONObject body){
    HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(apiBase+path).openConnection();c.setRequestMethod(method);c.setDoOutput(true);c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes("UTF-8"));}return c.getResponseCode();}catch(Exception e){return -1;}finally{if(c!=null)c.disconnect();}
  }
  private static class JSONObjectSafe{
    JSONObject make(String id,String url){JSONObject o=new JSONObject();try{o.put("deviceId",id);o.put("subscriptionUrl",url);o.put("consent",true);}catch(Exception ignored){}return o;}
    JSONObject delete(String id){JSONObject o=new JSONObject();try{o.put("deviceId",id);o.put("confirmDelete",true);}catch(Exception ignored){}return o;}
  }
}