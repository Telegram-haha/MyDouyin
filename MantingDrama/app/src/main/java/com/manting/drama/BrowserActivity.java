package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * First embedded-browser milestone for Manting Drama.
 * GeckoView is bundled in this APK; no external browser app is launched.
 */
public class BrowserActivity extends Activity {
  private static final String PREFS = "manting_browser";
  private static final String SEARCH_KEY = "search_engine";
  private static final String DEFAULT_ENGINE = "Bing";
  private static GeckoRuntime runtime;

  private final List<GeckoSession> tabs = new ArrayList<>();
  private int activeTab = 0;
  private GeckoView web;
  private EditText address;
  private TextView tabLabel;
  private Button backButton, forwardButton;
  private String currentUrl = "about:blank";

  private int dp(float v) {
    return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
  }

  private static synchronized GeckoRuntime getRuntime(Activity activity) {
    if (runtime == null) {
      GeckoRuntimeSettings settings = new GeckoRuntimeSettings.Builder()
          .javaScriptEnabled(true)
          .consoleOutput(false)
          .build();
      runtime = GeckoRuntime.create(activity.getApplicationContext(), settings);
    }
    return runtime;
  }

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    buildBrowserUi();
    createTab("https://www.bing.com/");
  }

  private TextView text(String value, int size, boolean bold) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(size);
    t.setTextColor(Color.WHITE);
    if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
    t.setGravity(Gravity.CENTER);
    t.setFocusable(true);
    return t;
  }

  private Button button(String label, Runnable action) {
    Button b = new Button(this);
    b.setText(label);
    b.setTextSize(12);
    b.setTextColor(Color.WHITE);
    b.setAllCaps(false);
    b.setOnClickListener(v -> action.run());
    return b;
  }

  private void buildBrowserUi() {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.rgb(24, 19, 39));

    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(6), dp(3), dp(6), dp(3));
    bar.setBackgroundColor(Color.rgb(54, 39, 77));

    backButton = button("‹", this::goBack);
    bar.addView(backButton, new LinearLayout.LayoutParams(dp(44), dp(42)));
    forwardButton = button("›", this::goForward);
    bar.addView(forwardButton, new LinearLayout.LayoutParams(dp(44), dp(42)));
    bar.addView(button("↻", this::reload), new LinearLayout.LayoutParams(dp(44), dp(42)));

    address = new EditText(this);
    address.setSingleLine(true);
    address.setTextSize(14);
    address.setTextColor(Color.WHITE);
    address.setHintTextColor(0xFFCCBEDD);
    address.setHint("输入网址或搜索内容");
    address.setSelectAllOnFocus(true);
    address.setImeOptions(EditorInfo.IME_ACTION_GO);
    address.setPadding(dp(12), 0, dp(12), 0);
    address.setBackgroundColor(0xFF76618E);
    address.setOnEditorActionListener((v, action, event) -> {
      if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH ||
          (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
        navigate(address.getText().toString());
        return true;
      }
      return false;
    });
    bar.addView(address, new LinearLayout.LayoutParams(0, dp(42), 1f));
    bar.addView(button("前往", () -> navigate(address.getText().toString())),
        new LinearLayout.LayoutParams(dp(62), dp(42)));
    root.addView(bar);

    LinearLayout tabsBar = new LinearLayout(this);
    tabsBar.setGravity(Gravity.CENTER_VERTICAL);
    tabsBar.setPadding(dp(8), 0, dp(8), 0);
    tabsBar.setBackgroundColor(Color.rgb(39, 29, 57));
    tabLabel = text("标签 1", 12, true);
    tabsBar.addView(tabLabel, new LinearLayout.LayoutParams(0, dp(34), 1f));
    tabsBar.addView(button("标签列表", this::showTabs), new LinearLayout.LayoutParams(-2, dp(34)));
    tabsBar.addView(button("+ 新标签", () -> createTab("https://www.bing.com/")),
        new LinearLayout.LayoutParams(-2, dp(34)));
    tabsBar.addView(button("搜索设置", this::chooseSearchEngine),
        new LinearLayout.LayoutParams(-2, dp(34)));
    root.addView(tabsBar);

    web = new GeckoView(this);
    web.setFocusable(true);
    web.setFocusableInTouchMode(true);
    root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));

    LinearLayout bottom = new LinearLayout(this);
    bottom.setGravity(Gravity.CENTER_VERTICAL);
    bottom.setPadding(dp(8), 0, dp(8), 0);
    bottom.setBackgroundColor(Color.rgb(39, 29, 57));
    bottom.addView(button("主页", () -> navigate("https://www.bing.com/")),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    bottom.addView(button("书签", () -> Toast.makeText(this,
        "书签管理将在下一阶段接入", Toast.LENGTH_SHORT).show()),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    bottom.addView(button("历史", () -> Toast.makeText(this,
        "浏览历史将在下一阶段接入", Toast.LENGTH_SHORT).show()),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    root.addView(bottom);
    setContentView(root);
  }

  private void createTab(String initialUrl) {
    GeckoSession session = new GeckoSession();
    session.setContentDelegate(new GeckoSession.ContentDelegate() {});
    session.open(getRuntime(this));
    tabs.add(session);
    activeTab = tabs.size() - 1;
    web.setSession(session);
    currentUrl = initialUrl;
    address.setText(initialUrl);
    tabLabel.setText("标签 " + (activeTab + 1) + " / " + tabs.size());
    session.loadUri(initialUrl);
    web.requestFocus();
    updateNavButtons();
  }

  private void switchTab(int index) {
    if (index < 0 || index >= tabs.size()) return;
    activeTab = index;
    GeckoSession session = tabs.get(activeTab);
    web.releaseSession();
    web.setSession(session);
    tabLabel.setText("标签 " + (activeTab + 1) + " / " + tabs.size());
    updateNavButtons();
  }

  private void showTabs() {
    if (tabs.isEmpty()) return;
    String[] labels = new String[tabs.size()];
    for (int i = 0; i < tabs.size(); i++) labels[i] = "标签 " + (i + 1) + (i == activeTab ? "（当前）" : "");
    new AlertDialog.Builder(this).setTitle("打开的网页")
        .setItems(labels, (d, which) -> switchTab(which))
        .setNegativeButton("关闭当前标签", (d, w) -> closeCurrentTab())
        .setNeutralButton("完成", null).show();
  }

  private void closeCurrentTab() {
    if (tabs.isEmpty()) return;
    GeckoSession removed = tabs.remove(activeTab);
    removed.close();
    if (tabs.isEmpty()) {
      createTab("https://www.bing.com/");
      return;
    }
    activeTab = Math.min(activeTab, tabs.size() - 1);
    switchTab(activeTab);
  }

  private void navigate(String input) {
    String value = input == null ? "" : input.trim();
    if (value.isEmpty()) return;
    String target;
    if (value.matches("(?i)^https?://.*")) {
      target = value;
    } else if (value.matches("(?i)^[a-z0-9.-]+\\.[a-z]{2,}([/:?#].*)?$") && !value.contains(" ")) {
      target = "https://" + value;
    } else {
      String engine = getSharedPreferences(PREFS, MODE_PRIVATE).getString(SEARCH_KEY, DEFAULT_ENGINE);
      try {
        String q = java.net.URLEncoder.encode(value, "UTF-8");
        if ("百度".equals(engine)) target = "https://www.baidu.com/s?wd=" + q;
        else if ("Google".equals(engine)) target = "https://www.google.com/search?q=" + q;
        else if ("DuckDuckGo".equals(engine)) target = "https://duckduckgo.com/?q=" + q;
        else target = "https://www.bing.com/search?q=" + q;
      } catch (Exception e) { target = "https://www.bing.com/"; }
    }
    currentUrl = target;
    address.setText(target);
    tabs.get(activeTab).loadUri(target);
    web.requestFocus();
  }

  private void reload() {
    if (!tabs.isEmpty()) tabs.get(activeTab).reload();
  }

  private void goBack() {
    if (!tabs.isEmpty()) tabs.get(activeTab).goBack();
  }

  private void goForward() {
    if (!tabs.isEmpty()) tabs.get(activeTab).goForward();
  }

  private void updateNavButtons() {
    if (backButton != null) backButton.setEnabled(!tabs.isEmpty());
    if (forwardButton != null) forwardButton.setEnabled(!tabs.isEmpty());
  }

  private void chooseSearchEngine() {
    String[] engines = {"Bing", "百度", "Google", "DuckDuckGo"};
    SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
    int selected = java.util.Arrays.asList(engines).indexOf(prefs.getString(SEARCH_KEY, DEFAULT_ENGINE));
    new AlertDialog.Builder(this).setTitle("默认搜索引擎")
        .setSingleChoiceItems(engines, Math.max(0, selected), (dialog, which) -> {
          prefs.edit().putString(SEARCH_KEY, engines[which]).apply();
          dialog.dismiss();
          Toast.makeText(this, "已设置默认搜索引擎：" + engines[which], Toast.LENGTH_SHORT).show();
        }).setNegativeButton("取消", null).show();
  }

  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_BACK && !tabs.isEmpty()) {
      tabs.get(activeTab).goBack();
      return true;
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override protected void onDestroy() {
    if (web != null) web.releaseSession();
    for (GeckoSession session : tabs) {
      try { session.close(); } catch (Exception ignored) {}
    }
    tabs.clear();
    super.onDestroy();
  }
}
