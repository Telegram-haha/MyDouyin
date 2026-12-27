package com.manting.drama;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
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
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.net.http.SslError;

/** Opens only HTTPS official catalog portals; it never extracts or rewrites media streams. */
public class PortalActivity extends Activity {
  public static final String EXTRA_URL = "manting_portal_url";
  public static final String EXTRA_TITLE = "manting_portal_title";
  private WebView webView;
  private String pageUrl = "";
  private boolean webProxyApplied = false;

  private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    pageUrl = getIntent().getStringExtra(EXTRA_URL);
    if (pageUrl == null || !pageUrl.startsWith("https://")) {
      Toast.makeText(this, "仅允许打开 HTTPS 官方入口", Toast.LENGTH_LONG).show();
      finish();
      return;
    }
    getWindow().getDecorView().setSystemUiVisibility(
      View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    );
    if (ProxySettings.isEnabled(this)) {
      webProxyApplied = ProxySettings.applyWebViewProxy(this, command -> command.run(), () -> {});
      if (!webProxyApplied) Toast.makeText(this, "当前网页组件仅支持无认证 HTTP 代理；此代理类型不适用于网页入口，播放器仍会使用已保存代理。", Toast.LENGTH_LONG).show();
    }

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(0xFF101B2B);

    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(12), dp(4), dp(12), dp(4));
    TextView title = new TextView(this);
    title.setText(getIntent().getStringExtra(EXTRA_TITLE) == null ? "官方内容入口" : getIntent().getStringExtra(EXTRA_TITLE));
    title.setTextColor(0xFFFFFFFF);
    title.setTextSize(16);
    title.setSingleLine(true);
    title.setEllipsize(android.text.TextUtils.TruncateAt.END);
    bar.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));

    Button external = new Button(this);
    external.setText("系统浏览器打开");
    external.setFocusable(true);
    external.setOnClickListener(v -> openExternal());
    bar.addView(external, new LinearLayout.LayoutParams(-2, dp(42)));
    root.addView(bar);

    try { webView = new WebView(this); }
    catch (RuntimeException unavailable) {
      Toast.makeText(this, "设备缺少可用的系统网页组件，正在尝试系统浏览器", Toast.LENGTH_LONG).show();
      openExternal();
      finish();
      return;
    }
    webView.setFocusable(true);
    webView.setFocusableInTouchMode(true);
    WebSettings settings = webView.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setMediaPlaybackRequiresUserGesture(true);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setSupportZoom(false);
    settings.setBuiltInZoomControls(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    if (Build.VERSION.SDK_INT >= 26) settings.setSafeBrowsingEnabled(true);

    webView.setWebChromeClient(new WebChromeClient());
    webView.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        if ("https".equalsIgnoreCase(uri.getScheme())) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (Exception e) { Toast.makeText(PortalActivity.this, "系统无法打开此链接", Toast.LENGTH_SHORT).show(); }
        return true;
      }
      @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
        handler.cancel();
        Toast.makeText(PortalActivity.this, "安全证书校验失败，已阻止打开页面", Toast.LENGTH_LONG).show();
      }
      @Override public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
        if (request.isForMainFrame()) Toast.makeText(PortalActivity.this, "官方页面加载失败，可尝试系统浏览器或检查网络", Toast.LENGTH_LONG).show();
      }
    });
    root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));
    setContentView(root);
    webView.loadUrl(pageUrl);
    webView.requestFocus();
  }

  private void openExternal() {
    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl))); }
    catch (Exception e) { Toast.makeText(this, "设备没有可用的浏览器或官方应用", Toast.LENGTH_LONG).show(); }
  }

  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_BACK && webView != null && webView.canGoBack()) {
      webView.goBack();
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override protected void onDestroy() {
    if (webProxyApplied) ProxySettings.clearWebViewProxy(command -> command.run());
    if (webView != null) {
      webView.stopLoading();
      webView.setWebChromeClient(null);
      webView.setWebViewClient(null);
      webView.destroy();
      webView = null;
    }
    super.onDestroy();
  }
}
