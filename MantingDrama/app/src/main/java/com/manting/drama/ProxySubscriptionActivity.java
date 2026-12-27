package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.graphics.Color;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ProxySubscriptionActivity extends Activity {
  private EditText host, port, username, password;
  private Spinner type;
  private TextView status;

  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

  @Override public void onCreate(Bundle state){
    super.onCreate(state);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    ScrollView scroll=new ScrollView(this);
    LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(26),dp(18),dp(26),dp(18));root.setBackgroundColor(Color.rgb(7,18,35));scroll.addView(root);

    TextView title=new TextView(this);title.setText("代理设置（仅本机保存）");title.setTextSize(23);title.setTextColor(Color.WHITE);root.addView(title);
    TextView intro=new TextView(this);
    intro.setText("填写投影仪能够连接到的 HTTP 代理或无认证 SOCKS5 代理地址。地址、端口和凭据只保存在本机；不会上传订阅链接、账号或密码。播放器会使用这里的代理。HTTP 代理的 Basic 认证在传输中不加密，带认证代理只建议用于可信局域网。");
    intro.setTextColor(Color.LTGRAY);intro.setTextSize(14);intro.setPadding(0,dp(8),0,dp(12));root.addView(intro);

    type=new Spinner(this);
    ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"HTTP 代理（支持账号密码）","SOCKS5 代理（无认证）"});
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);type.setAdapter(adapter);
    type.setSelection("SOCKS5".equals(ProxySettings.type(this))?1:0);
    root.addView(fieldLabel("代理类型"));root.addView(type,new LinearLayout.LayoutParams(-1,dp(44)));

    host=edit("代理服务器地址，例如 192.168.1.10",false);root.addView(fieldLabel("服务器地址"));root.addView(host,new LinearLayout.LayoutParams(-1,dp(46)));
    port=edit("端口，例如 8080 或 1080",false);port.setInputType(InputType.TYPE_CLASS_NUMBER);root.addView(fieldLabel("端口"));root.addView(port,new LinearLayout.LayoutParams(-1,dp(46)));
    username=edit("HTTP 代理用户名（可留空）",false);root.addView(fieldLabel("用户名"));root.addView(username,new LinearLayout.LayoutParams(-1,dp(46)));
    password=edit("HTTP 代理密码（可留空）",true);root.addView(fieldLabel("密码"));root.addView(password,new LinearLayout.LayoutParams(-1,dp(46)));

    String savedHost=ProxySettings.host(this);int savedPort=ProxySettings.port(this);String[] auth=ProxySettings.credentials(this);
    host.setText(savedHost);if(savedPort>0)port.setText(String.valueOf(savedPort));username.setText(auth[0]);password.setText(auth[1]);

    LinearLayout buttons=new LinearLayout(this);buttons.setOrientation(LinearLayout.HORIZONTAL);
    Button save=new Button(this);save.setText("保存到本机");buttons.addView(save,new LinearLayout.LayoutParams(0,dp(48),1));
    Button test=new Button(this);test.setText("测试代理");buttons.addView(test,new LinearLayout.LayoutParams(0,dp(48),1));
    root.addView(buttons);
    Button clear=new Button(this);clear.setText("关闭并清除代理");root.addView(clear,new LinearLayout.LayoutParams(-1,dp(46)));
    status=new TextView(this);status.setTextColor(Color.LTGRAY);status.setTextSize(13);status.setPadding(0,dp(10),0,dp(6));
    status.setText(ProxySettings.isEnabled(this)?"本机代理已配置。更改后重新打开播放器即可使用新设置。":"尚未配置代理，播放器将直接连接网络。");root.addView(status);
    TextView back=new TextView(this);back.setText("返回");back.setTextColor(Color.WHITE);back.setTextSize(16);back.setFocusable(true);back.setPadding(dp(12),dp(12),dp(12),dp(14));back.setOnClickListener(v->finish());root.addView(back);

    save.setOnClickListener(v->saveLocal());
    test.setOnClickListener(v->testProxy());
    clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("关闭代理").setMessage("将清除本机保存的代理地址和加密凭据，不会影响其他应用。确定继续吗？").setNegativeButton("取消",null).setPositiveButton("确认清除",(d,w)->{ProxySettings.clear(this);host.setText("");port.setText("");username.setText("");password.setText("");status.setText("代理已关闭，设置仅在本机清除。");}).show());
    setContentView(scroll);save.requestFocus();
  }

  private TextView fieldLabel(String text){TextView v=new TextView(this);v.setText(text);v.setTextColor(Color.WHITE);v.setTextSize(13);v.setPadding(0,dp(7),0,dp(2));return v;}
  private EditText edit(String hint,boolean secret){
    EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(14);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);e.setHint(hint);e.setPadding(dp(12),dp(4),dp(12),dp(4));e.setBackgroundColor(Color.rgb(22,42,68));
    if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
    return e;
  }
  private boolean readForm(boolean save){
    String h=host.getText().toString().trim();String p=port.getText().toString().trim();String u=username.getText().toString();String pw=password.getText().toString();
    if(!ProxySettings.validHost(h)){status.setText("代理地址格式不正确，请只填写主机名或 IP，不要添加 http://。");return false;}
    int n;try{n=Integer.parseInt(p);}catch(Exception e){status.setText("端口必须是 1 至 65535 之间的数字。");return false;}
    if(n<1||n>65535){status.setText("端口必须是 1 至 65535 之间的数字。");return false;}
    boolean socks=type.getSelectedItemPosition()==1;
    if(socks&&!u.isEmpty()){status.setText("当前 SOCKS5 模式只支持无认证代理，请清空用户名和密码，或改用 HTTP 代理。");return false;}
    if(save){
      try{ProxySettings.save(this,h,n,socks?"SOCKS5":"HTTP",u,pw);status.setText("代理配置已加密保存在本机，不会上传到服务器。重新打开播放器后生效。");}
      catch(Exception e){status.setText("保存失败："+e.getMessage());return false;}
    }
    return true;
  }
  private void saveLocal(){readForm(true);}

  private void testProxy(){
    if(!readForm(false))return;
    String h=host.getText().toString().trim();int p=Integer.parseInt(port.getText().toString().trim());
    String u=username.getText().toString();String pw=password.getText().toString();
    String t=type.getSelectedItemPosition()==1?"SOCKS5":"HTTP";
    status.setText("正在通过代理测试 HTTPS 连接……");
    new Thread(()->{
      int code=-1;String error="";
      try{
        OkHttpClient client=ProxySettings.createClient(h,p,t,u,pw);
        Request request=new Request.Builder().url("https://example.com/").get().build();
        try(Response response=client.newCall(request).execute()){code=response.code();}
      }catch(Exception e){error=e.getClass().getSimpleName()+": "+(e.getMessage()==null?"连接失败":e.getMessage());}
      final int result=code;final String detail=error;
      runOnUiThread(()->{
        if(result>=200&&result<500)status.setText("代理连接成功，测试网站返回 HTTP "+result+"。请再测试实际电视台或影视来源。");
        else status.setText("代理测试未通过："+(detail.isEmpty()?"HTTP "+result:detail)+"。请检查主机、端口、代理类型和网络。");
      });
    }).start();
  }
}
