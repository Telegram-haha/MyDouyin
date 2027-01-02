package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.Intent;
import android.net.Uri;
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
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.WebResponse;
import org.mozilla.geckoview.StorageController;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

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
  private final Map<GeckoSession, String> tabUrls = new HashMap<>();
  private final Map<GeckoSession, String> tabTitles = new HashMap<>();
  private int activeTab = 0;
  private GeckoView web;
  private EditText address;
  private TextView tabLabel;
  private Button backButton, forwardButton;
  private String currentUrl = "about:blank";
  private String currentTitle = "新标签页";
  private boolean canGoBack = false;
  private boolean canGoForward = false;
  private static final int REQUEST_SAVE_DOWNLOAD = 7301;
  private static final int REQUEST_PICK_UPLOAD = 7302;
  private WebResponse pendingDownload;
  private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> pendingFileResult;
  private GeckoSession.PromptDelegate.FilePrompt pendingFilePrompt;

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
    restoreTabs();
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
    bottom.addView(button("书签", this::showBookmarks),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    bottom.addView(button("历史", this::showHistory),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    bottom.addView(button("隐私设置", this::showPrivacySettings),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    bottom.addView(button("下载管理", this::showDownloads),
        new LinearLayout.LayoutParams(0, dp(38), 1f));
    root.addView(bottom);
    setContentView(root);
  }

  private void createTab(String initialUrl) {
    GeckoSession session = new GeckoSession();
    session.setContentDelegate(new GeckoSession.ContentDelegate() {
      @Override public void onTitleChange(GeckoSession changed, String title) {
        String safeTitle = (title == null || title.trim().isEmpty()) ? tabUrls.get(changed) : title.trim();
        tabTitles.put(changed, safeTitle == null ? "" : safeTitle);
        if (isActiveSession(changed)) {
          currentTitle = tabTitles.get(changed);
          addHistoryEntry(currentTitle, currentUrl);
          updateTabLabel();
        }
      }
      @Override public void onCloseRequest(GeckoSession changed) {
        int index = tabs.indexOf(changed);
        if (index >= 0) { activeTab = index; closeCurrentTab(); }
      }
      @Override public void onExternalResponse(GeckoSession changed, WebResponse response) {
        if (response == null || response.body == null) return;
        pendingDownload = response;
        String responseMime = response.headers.get("content-type");
        final String mime = (responseMime == null || responseMime.trim().isEmpty())
            ? "application/octet-stream" : responseMime;
        String filename = downloadFileName(response.uri, mime);
        new AlertDialog.Builder(BrowserActivity.this)
            .setTitle("下载文件")
            .setMessage("是否保存此文件？\\n" + filename + "\\n" + mime)
            .setPositiveButton("保存到设备", (dialog, which) -> requestDownloadDestination(filename, mime))
            .setNegativeButton("取消", (dialog, which) -> closePendingDownload())
            .setOnCancelListener(dialog -> closePendingDownload())
            .show();
      }
    });
    session.setPromptDelegate(new GeckoSession.PromptDelegate() {
      @Override public GeckoResult<GeckoSession.PromptDelegate.PromptResponse> onFilePrompt(
          GeckoSession changed, GeckoSession.PromptDelegate.FilePrompt prompt) {
        return requestUploadFile(prompt);
      }
    });
    session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
      @Override public void onPageStart(GeckoSession changed, String url) {
        tabUrls.put(changed, url == null ? "" : url);
        if (isActiveSession(changed)) {
          currentUrl = url == null ? "" : url;
          address.setText(currentUrl);
        }
      }
    });
    session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
      @Override public void onLocationChange(GeckoSession changed, String url,
          List<GeckoSession.PermissionDelegate.ContentPermission> permissions, Boolean hasUserGesture) {
        if (url == null || url.isEmpty()) return;
        tabUrls.put(changed, url);
        if (!isActiveSession(changed)) return;
        currentUrl = url;
        address.setText(url);
        if (url.startsWith("http://") || url.startsWith("https://")) addHistoryEntry(currentTitle, url);
      }
      @Override public void onCanGoBack(GeckoSession changed, boolean value) {
        if (isActiveSession(changed)) { canGoBack = value; updateNavButtons(); }
      }
      @Override public void onCanGoForward(GeckoSession changed, boolean value) {
        if (isActiveSession(changed)) { canGoForward = value; updateNavButtons(); }
      }
    });
    session.open(getRuntime(this));
    tabs.add(session);
    tabUrls.put(session, initialUrl);
    tabTitles.put(session, initialUrl);
    activeTab = tabs.size() - 1;
    web.setSession(session);
    currentUrl = initialUrl;
    currentTitle = "新标签页";
    canGoBack = false;
    canGoForward = false;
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
    currentUrl = tabUrls.containsKey(session) ? tabUrls.get(session) : "about:blank";
    currentTitle = tabTitles.containsKey(session) ? tabTitles.get(session) : currentUrl;
    address.setText(currentUrl);
    updateTabLabel();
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
    tabUrls.remove(removed);
    tabTitles.remove(removed);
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
    if (!tabs.isEmpty() && canGoBack) tabs.get(activeTab).goBack();
  }

  private void goForward() {
    if (!tabs.isEmpty() && canGoForward) tabs.get(activeTab).goForward();
  }

  private boolean isActiveSession(GeckoSession session) {
    return activeTab >= 0 && activeTab < tabs.size() && tabs.get(activeTab) == session;
  }

  private void saveTabs() {
    org.json.JSONArray saved = new org.json.JSONArray();
    for (GeckoSession session : tabs) {
      String url = tabUrls.get(session);
      if (url != null && !url.isEmpty() && !"about:blank".equals(url)) saved.put(url);
    }
    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
        .putString("open_tabs", saved.toString())
        .putInt("active_tab", Math.max(0, Math.min(activeTab, saved.length() - 1)))
        .apply();
  }

  private void restoreTabs() {
    org.json.JSONArray saved = readStoredArray("open_tabs");
    if (saved.length() == 0) {
      createTab("https://www.bing.com/");
      return;
    }
    int active = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("active_tab", 0);
    for (int i = 0; i < saved.length(); i++) {
      String url = saved.optString(i, "");
      if (url.startsWith("https://") || url.startsWith("http://")) createTab(url);
    }
    if (!tabs.isEmpty()) switchTab(Math.max(0, Math.min(active, tabs.size() - 1)));
    else createTab("https://www.bing.com/");
  }

  @Override protected void onPause() {
    saveTabs();
    super.onPause();
  }

  private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> requestUploadFile(
      GeckoSession.PromptDelegate.FilePrompt prompt) {
    cancelPendingFilePrompt();
    GeckoResult<GeckoSession.PromptDelegate.PromptResponse> result = new GeckoResult<>();
    pendingFileResult = result;
    pendingFilePrompt = prompt;

    Intent picker;
    if (prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.FOLDER) {
      picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    } else {
      picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      picker.addCategory(Intent.CATEGORY_OPENABLE);
      String[] accepted = prompt.mimeTypes;
      if (accepted == null || accepted.length == 0) {
        picker.setType("*/*");
      } else if (accepted.length == 1 && isMimeType(accepted[0])) {
        picker.setType(accepted[0]);
      } else {
        picker.setType("*/*");
        picker.putExtra(Intent.EXTRA_MIME_TYPES, accepted);
      }
      picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,
          prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE);
    }
    picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
    try {
      startActivityForResult(picker, REQUEST_PICK_UPLOAD);
    } catch (Exception e) {
      pendingFileResult = null;
      pendingFilePrompt = null;
      result.completeExceptionally(e);
    }
    return result;
  }

  private boolean isMimeType(String value) {
    if (value == null) return false;
    int separator = value.indexOf('/');
    return separator > 0 && separator < value.length() - 1
        && value.indexOf(' ') < 0 && value.indexOf(';') < 0;
  }

  private void completeUploadFilePicker(int resultCode, Intent data) {
    GeckoResult<GeckoSession.PromptDelegate.PromptResponse> result = pendingFileResult;
    GeckoSession.PromptDelegate.FilePrompt prompt = pendingFilePrompt;
    pendingFileResult = null;
    pendingFilePrompt = null;
    if (result == null || prompt == null) return;

    if (resultCode != RESULT_OK || data == null) {
      result.complete(prompt.dismiss());
      return;
    }

    ArrayList<Uri> selected = new ArrayList<>();
    if (data.getClipData() != null) {
      for (int i = 0; i < data.getClipData().getItemCount(); i++) {
        Uri uri = data.getClipData().getItemAt(i).getUri();
        if (uri != null && !selected.contains(uri)) selected.add(uri);
      }
    }
    if (selected.isEmpty() && data.getData() != null) selected.add(data.getData());
    if (selected.isEmpty()) {
      result.complete(prompt.dismiss());
      return;
    }

    int granted = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    if ((data.getFlags() & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0 && granted != 0) {
      for (Uri uri : selected) {
        try { getContentResolver().takePersistableUriPermission(uri, granted); }
        catch (Exception ignored) { /* A temporary read grant is still valid for this upload. */ }
      }
    }

    try {
      GeckoSession.PromptDelegate.PromptResponse response;
      if (prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE) {
        response = prompt.confirm(this, selected.toArray(new Uri[0]));
      } else {
        response = prompt.confirm(this, selected.get(0));
      }
      result.complete(response);
    } catch (Exception e) {
      result.completeExceptionally(e);
    }
  }

  private void cancelPendingFilePrompt() {
    if (pendingFileResult != null && pendingFilePrompt != null) {
      try { pendingFileResult.complete(pendingFilePrompt.dismiss()); }
      catch (Exception ignored) { }
    }
    pendingFileResult = null;
    pendingFilePrompt = null;
  }

  private void updateNavButtons() {
    if (backButton != null) backButton.setEnabled(canGoBack);
    if (forwardButton != null) forwardButton.setEnabled(canGoForward);
  }

  private void updateTabLabel() {
    if (tabLabel == null) return;
    String title = currentTitle == null ? "" : currentTitle;
    if (title.length() > 26) title = title.substring(0, 23) + "...";
    tabLabel.setText(title + "  ·  " + (activeTab + 1) + "/" + tabs.size());
  }

  private org.json.JSONArray readStoredArray(String key) {
    String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(key, "[]");
    try { return new org.json.JSONArray(raw); }
    catch (org.json.JSONException e) { return new org.json.JSONArray(); }
  }

  private void addHistoryEntry(String title, String url) {
    if (url == null || url.isEmpty() || url.startsWith("about:")) return;
    org.json.JSONArray old = readStoredArray("history");
    org.json.JSONArray next = new org.json.JSONArray();
    try {
      for (int i = 0; i < old.length(); i++) {
        org.json.JSONObject item = old.optJSONObject(i);
        if (item != null && !url.equals(item.optString("url"))) next.put(item);
      }
      org.json.JSONObject item = new org.json.JSONObject();
      item.put("title", title == null || title.isEmpty() ? url : title);
      item.put("url", url);
      item.put("visited", System.currentTimeMillis());
      next.put(item);
      while (next.length() > 100) {
        org.json.JSONArray trimmed = new org.json.JSONArray();
        for (int i = 1; i < next.length(); i++) trimmed.put(next.get(i));
        next = trimmed;
      }
      getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("history", next.toString()).apply();
    } catch (org.json.JSONException ignored) { }
  }

  private void showHistory() {
    org.json.JSONArray entries = readStoredArray("history");
    if (entries.length() == 0) {
      Toast.makeText(this, "暂时没有浏览记录", Toast.LENGTH_SHORT).show();
      return;
    }
    String[] labels = new String[entries.length()];
    String[] urls = new String[entries.length()];
    for (int i = entries.length() - 1, j = 0; i >= 0; i--, j++) {
      org.json.JSONObject item = entries.optJSONObject(i);
      urls[j] = item == null ? "" : item.optString("url");
      labels[j] = item == null ? urls[j] : item.optString("title", urls[j]);
    }
    new AlertDialog.Builder(this).setTitle("浏览历史")
        .setItems(labels, (dialog, which) -> navigate(urls[which]))
        .setNeutralButton("清空历史", (dialog, which) ->
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("history", "[]").apply())
        .setNegativeButton("关闭", null).show();
  }

  private void showPrivacySettings() {
    String[] actions = {"清空浏览历史", "清除网站数据（Cookie、缓存、站点存储和网站权限）"};
    new AlertDialog.Builder(this).setTitle("隐私设置")
        .setItems(actions, (dialog, which) -> {
          if (which == 0) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("history", "[]").apply();
            Toast.makeText(this, "浏览历史已清空", Toast.LENGTH_SHORT).show();
          } else {
            new AlertDialog.Builder(this).setTitle("清除网站数据")
                .setMessage("这会退出已登录的网站，并清除所有网站保存的 Cookie、缓存、站点存储和权限。书签不会删除。是否继续？")
                .setPositiveButton("清除", (d, w) -> clearWebsiteData())
                .setNegativeButton("取消", null).show();
          }
        }).setNegativeButton("关闭", null).show();
  }

  private void clearWebsiteData() {
    saveTabs();
    if (web != null) web.releaseSession();
    for (GeckoSession session : tabs) {
      try { session.close(); } catch (Exception ignored) { }
    }
    tabs.clear();
    tabUrls.clear();
    tabTitles.clear();
    activeTab = 0;
    getRuntime(this).getStorageController().clearData(StorageController.ClearFlags.SITE_DATA)
        .accept(value -> runOnUiThread(() -> {
          restoreTabs();
          Toast.makeText(this, "网站数据已清除", Toast.LENGTH_LONG).show();
        }), error -> runOnUiThread(() -> {
          restoreTabs();
          Toast.makeText(this, "清除网站数据失败，请稍后重试", Toast.LENGTH_LONG).show();
        }));
  }

  private void showBookmarks() {
    org.json.JSONArray entries = readStoredArray("bookmarks");
    List<String> labels = new ArrayList<>();
    List<String> urls = new ArrayList<>();
    for (int i = 0; i < entries.length(); i++) {
      org.json.JSONObject item = entries.optJSONObject(i);
      if (item != null) {
        urls.add(item.optString("url"));
        labels.add(item.optString("title", item.optString("url")));
      }
    }
    String[] actions = new String[labels.size() + 1];
    for (int i = 0; i < labels.size(); i++) actions[i] = labels.get(i);
    actions[actions.length - 1] = "＋ 收藏当前网页";
    new AlertDialog.Builder(this).setTitle("书签")
        .setItems(actions, (dialog, which) -> {
          if (which == actions.length - 1) addCurrentBookmark();
          else navigate(urls.get(which));
        })
        .setNeutralButton("管理/删除", (dialog, which) -> showBookmarkManager())
        .setNegativeButton("关闭", null).show();
  }

  private void showBookmarkManager() {
    org.json.JSONArray entries = readStoredArray("bookmarks");
    if (entries.length() == 0) {
      Toast.makeText(this, "目前没有保存的书签", Toast.LENGTH_SHORT).show();
      return;
    }
    String[] labels = new String[entries.length()];
    String[] urls = new String[entries.length()];
    for (int i = 0; i < entries.length(); i++) {
      org.json.JSONObject item = entries.optJSONObject(i);
      urls[i] = item == null ? "" : item.optString("url", "");
      labels[i] = (item == null ? urls[i] : item.optString("title", urls[i])) + "  ·  删除";
    }
    new AlertDialog.Builder(this).setTitle("管理书签")
        .setItems(labels, (dialog, which) -> new AlertDialog.Builder(this)
            .setTitle("删除书签")
            .setMessage("确定删除“" + labels[which].replace("  ·  删除", "") + "”吗？")
            .setPositiveButton("删除", (confirm, selected) -> deleteBookmark(urls[which]))
            .setNegativeButton("取消", null).show())
        .setNeutralButton("清空全部", (dialog, which) -> new AlertDialog.Builder(this)
            .setTitle("清空书签")
            .setMessage("确定删除全部已保存的书签吗？此操作不会删除浏览历史。")
            .setPositiveButton("全部清空", (confirm, selected) ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("bookmarks", "[]").apply())
            .setNegativeButton("取消", null).show())
        .setNegativeButton("关闭", null).show();
  }

  private void deleteBookmark(String url) {
    org.json.JSONArray old = readStoredArray("bookmarks");
    org.json.JSONArray next = new org.json.JSONArray();
    for (int i = 0; i < old.length(); i++) {
      org.json.JSONObject item = old.optJSONObject(i);
      if (item != null && !url.equals(item.optString("url"))) next.put(item);
    }
    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("bookmarks", next.toString()).apply();
    Toast.makeText(this, "书签已删除", Toast.LENGTH_SHORT).show();
  }

  private void addCurrentBookmark() {
    if (currentUrl == null || !(currentUrl.startsWith("http://") || currentUrl.startsWith("https://"))) {
      Toast.makeText(this, "当前页面不能加入书签", Toast.LENGTH_SHORT).show();
      return;
    }
    org.json.JSONArray entries = readStoredArray("bookmarks");
    for (int i = 0; i < entries.length(); i++) {
      org.json.JSONObject item = entries.optJSONObject(i);
      if (item != null && currentUrl.equals(item.optString("url"))) {
        Toast.makeText(this, "这个网页已经收藏", Toast.LENGTH_SHORT).show();
        return;
      }
    }
    try {
      org.json.JSONObject item = new org.json.JSONObject();
      item.put("title", currentTitle);
      item.put("url", currentUrl);
      entries.put(item);
      getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("bookmarks", entries.toString()).apply();
      Toast.makeText(this, "已加入书签", Toast.LENGTH_SHORT).show();
    } catch (org.json.JSONException e) {
      Toast.makeText(this, "保存书签失败", Toast.LENGTH_SHORT).show();
    }
  }

  private String downloadFileName(String source, String mime) {
    String name = "download";
    try {
      String path = Uri.parse(source).getLastPathSegment();
      if (path != null && !path.trim().isEmpty()) name = path;
    } catch (Exception ignored) { }
    name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
    if (!name.contains(".")) {
      String extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
      if (extension != null && !extension.isEmpty()) name += "." + extension;
    }
    return name;
  }

  private void requestDownloadDestination(String filename, String mime) {
    if (pendingDownload == null) return;
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(mime == null || mime.isEmpty() ? "application/octet-stream" : mime.split(";")[0].trim());
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    intent.putExtra(Intent.EXTRA_TITLE, filename);
    try { startActivityForResult(intent, REQUEST_SAVE_DOWNLOAD); }
    catch (Exception e) {
      Toast.makeText(this, "无法打开保存位置", Toast.LENGTH_LONG).show();
      closePendingDownload();
    }
  }

  private void closePendingDownload() {
    if (pendingDownload != null && pendingDownload.body != null) {
      try { pendingDownload.body.close(); } catch (Exception ignored) { }
    }
    pendingDownload = null;
  }

  @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode == REQUEST_PICK_UPLOAD) {
      completeUploadFilePicker(resultCode, data);
      return;
    }
    if (requestCode != REQUEST_SAVE_DOWNLOAD) return;
    if (resultCode != RESULT_OK || data == null || data.getData() == null || pendingDownload == null) {
      closePendingDownload();
      return;
    }
    final WebResponse response = pendingDownload;
    pendingDownload = null;
    final Uri destination = data.getData();
    int grantFlags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    if ((data.getFlags() & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0 && grantFlags != 0) {
      try { getContentResolver().takePersistableUriPermission(destination, grantFlags); }
      catch (Exception ignored) { /* The provider may issue a temporary grant only. */ }
    }
    final String downloadName = downloadFileName(response.uri, response.headers.get("content-type"));
    final String downloadMime = response.headers.get("content-type");
    new Thread(() -> {
      boolean success = false;
      try (java.io.InputStream input = response.body;
           java.io.OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
        if (output == null) throw new java.io.IOException("Cannot open destination");
        byte[] buffer = new byte[32768];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        output.flush();
        success = true;
      } catch (Exception ignored) { }
      final boolean saved = success;
      runOnUiThread(() -> {
        if (saved) {
          recordDownload(downloadName, downloadMime, destination);
          Toast.makeText(this, "文件已保存，可在下载管理中打开", Toast.LENGTH_LONG).show();
        } else {
          Toast.makeText(this, "下载失败，请重试", Toast.LENGTH_LONG).show();
        }
      });
    }, "manting-browser-download").start();
  }


  private void recordDownload(String filename, String mime, Uri uri) {
    try {
      org.json.JSONArray old = readStoredArray("downloads");
      org.json.JSONArray next = new org.json.JSONArray();
      org.json.JSONObject item = new org.json.JSONObject();
      item.put("name", filename == null ? "download" : filename);
      item.put("mime", mime == null ? "application/octet-stream" : mime.split(";")[0].trim());
      item.put("uri", uri.toString());
      item.put("savedAt", System.currentTimeMillis());
      next.put(item);
      for (int i = 0; i < old.length() && next.length() < 100; i++) {
        org.json.JSONObject previous = old.optJSONObject(i);
        if (previous != null && !uri.toString().equals(previous.optString("uri"))) next.put(previous);
      }
      getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("downloads", next.toString()).apply();
    } catch (org.json.JSONException e) {
      Toast.makeText(this, "文件已保存，但下载记录未能写入", Toast.LENGTH_LONG).show();
    }
  }

  private void showDownloads() {
    org.json.JSONArray entries = readStoredArray("downloads");
    if (entries.length() == 0) {
      Toast.makeText(this, "暂时没有已保存的下载", Toast.LENGTH_SHORT).show();
      return;
    }
    String[] labels = new String[entries.length()];
    String[] uris = new String[entries.length()];
    String[] mimes = new String[entries.length()];
    for (int i = entries.length() - 1, j = 0; i >= 0; i--, j++) {
      org.json.JSONObject item = entries.optJSONObject(i);
      labels[j] = item == null ? "未知文件" : item.optString("name", "未知文件");
      uris[j] = item == null ? "" : item.optString("uri", "");
      mimes[j] = item == null ? "*/*" : item.optString("mime", "*/*");
    }
    new AlertDialog.Builder(this).setTitle("已保存的下载")
        .setItems(labels, (dialog, which) -> openDownloadedFile(uris[which], mimes[which]))
        .setNeutralButton("清空记录", (dialog, which) ->
            new AlertDialog.Builder(this).setTitle("清空下载记录")
                .setMessage("只清除浏览器中的下载记录，不会删除已保存到设备的文件。")
                .setPositiveButton("清空", (confirm, selected) ->
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("downloads", "[]").apply())
                .setNegativeButton("取消", null).show())
        .setNegativeButton("关闭", null).show();
  }

  private void openDownloadedFile(String rawUri, String mime) {
    if (rawUri == null || rawUri.isEmpty()) return;
    try {
      Uri uri = Uri.parse(rawUri);
      String resolvedMime = mime == null || mime.isEmpty() ? "*/*" : mime;
      Intent open = new Intent(Intent.ACTION_VIEW);
      open.setDataAndType(uri, resolvedMime);
      open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      if (open.resolveActivity(getPackageManager()) == null) {
        Toast.makeText(this, "设备上没有可打开此文件的应用", Toast.LENGTH_LONG).show();
        return;
      }
      startActivity(open);
    } catch (Exception e) {
      Toast.makeText(this, "无法打开该文件；它可能已被移动或删除", Toast.LENGTH_LONG).show();
    }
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
      if (canGoBack) { tabs.get(activeTab).goBack(); return true; }
      if (tabs.size() > 1) { closeCurrentTab(); return true; }
      return super.onKeyDown(keyCode, event);
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override protected void onDestroy() {
    cancelPendingFilePrompt();
    closePendingDownload();
    saveTabs();
    if (web != null) web.releaseSession();
    for (GeckoSession session : tabs) {
      try { session.close(); } catch (Exception ignored) {}
    }
    tabs.clear();
    tabUrls.clear();
    tabTitles.clear();
    super.onDestroy();
  }
}
