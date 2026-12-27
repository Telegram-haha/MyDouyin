package com.manting.drama;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.http.SslError;
import android.graphics.Color;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.net.Uri;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;

/** Opens an official broadcaster portal without extracting or bypassing its protected media streams. */
public class OfficialPortalActivity extends Activity {
  private WebView web;
  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

  @Override public void onCreate(Bundle state){
    super.onCreate(state);
    getWindow().getDecorView().setSystemUiVisibility(
      View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    );
    String url=getIntent().getStringExtra("url");
    String title=getIntent().getStringExtra("title");
    if(!isHttps(url)){Toast.makeText(this,"只允许打开 HTTPS 官方页面",Toast.LENGTH_LONG).show();finish();return;}

    LinearLayout root=new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.BLACK);
    LinearLayout bar=new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(16),0,dp(16),0);
    bar.setBackgroundColor(Color.rgb(10,24,43));
    TextView back=new TextView(this);
    back.setText("‹ 返回");
    back.setTextSize(16);
    back.setTextColor(Color.WHITE);
    back.setFocusable(true);
    back.setPadding(dp(8),dp(10),dp(18),dp(10));
    back.setOnClickListener(v->finish());
    bar.addView(back,new LinearLayout.LayoutParams(-2,dp(46)));
    TextView heading=new TextView(this);
    heading.setText(title==null?"官方页面":title);
    heading.setTextSize(16);
    heading.setTextColor(Color.WHITE);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    bar.addView(heading,new LinearLayout.LayoutParams(0,dp(46),1));
    root.addView(bar,new LinearLayout.LayoutParams(-1,dp(46)));

    web=new WebView(this);
    web.setBackgroundColor(Color.BLACK);
    web.setFocusable(true);
    WebSettings settings=web.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setJavaScriptCanOpenWindowsAutomatically(false);
    settings.setSupportMultipleWindows(false);
    settings.setDomStorageEnabled(true);
    settings.setMediaPlaybackRequiresUserGesture(true);
    android.webkit.CookieManager cookieManager=android.webkit.CookieManager.getInstance();
    cookieManager.setAcceptCookie(true);
    cookieManager.setAcceptThirdPartyCookies(web,true);
    settings.setSupportZoom(false);
    settings.setBuiltInZoomControls(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    web.setWebChromeClient(new WebChromeClient());
    root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
    setContentView(root);
    // YouTube requires an app-identifying HTTPS Referer for embedded playback in Android WebView.
    // Keep the package ID stable; do not replace it with a website or spoof another app.
    Map<String, String> playerHeaders = new HashMap<>();
    playerHeaders.put("Referer", "https://com.manting.drama/");
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
        String next=request.getUrl().toString();
        if(!isHttps(next)){Toast.makeText(OfficialPortalActivity.this,"已拦截非 HTTPS 跳转",Toast.LENGTH_SHORT).show();return true;}
        return false;
      }
      @Override public void onPageFinished(WebView view,String finishedUrl){
        Log.i("MantingOfficialPortal","MANTING_OFFICIAL_PLAYER_PAGE_FINISHED");
      }
      @Override public void onReceivedSslError(WebView view,SslErrorHandler handler,SslError error){
        handler.cancel();
        Toast.makeText(OfficialPortalActivity.this,"网页证书验证失败，已停止加载",Toast.LENGTH_LONG).show();
      }
    });
    web.loadUrl(url, playerHeaders);
    back.requestFocus();
  }

  private boolean isHttps(String value){
    if(value==null||value.trim().isEmpty())return false;
    try{return "https".equalsIgnoreCase(Uri.parse(value).getScheme());}
    catch(Exception e){return false;}
  }

  @Override public boolean onKeyDown(int keyCode,KeyEvent event){
    if(keyCode==KeyEvent.KEYCODE_BACK&&web!=null&&web.canGoBack()){web.goBack();return true;}
    return super.onKeyDown(keyCode,event);
  }

  @Override protected void onDestroy(){
    if(web!=null){
      web.stopLoading();
      web.loadUrl("about:blank");
      web.setWebChromeClient(null);
      web.setWebViewClient(null);
      web.removeAllViews();
      web.destroy();
      web=null;
    }
    super.onDestroy();
  }
}
