package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.documentfile.provider.DocumentFile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** SAF-based local media library for USB drives and user-selected folders. */
public class LocalMediaActivity extends Activity {
  public static final String EXTRA_FORCE_PICKER = "manting_local_media_force_picker";
  public static final String PREFS = "manting_local_media";
  private static final String KEY_TREES = "selected_media_trees";
  private static final String KEY_AUTO_SCAN = "auto_scan_on_mount";
  private static final int REQUEST_TREE = 810;
  private static final int MAX_MEDIA_ITEMS = 1200;
  private static final int MAX_VISITED_ENTRIES = 10000;
  // Bound the traversal frontier as well as visited nodes: some SAF providers
  // expose directories with very large child lists on low-memory TV devices.
  private static final int MAX_PENDING_ENTRIES = 1024;

  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService scanner = Executors.newSingleThreadExecutor();
  private final List<MediaEntry> mediaItems = new ArrayList<>();
  private LinearLayout root;
  private TextView status;
  private TextView storageStatus;
  private ListView list;
  private ArrayAdapter<MediaEntry> adapter;
  private Button scanButton;
  private boolean scanning = false;
  // Volume probing touches removable storage and can be slow on inexpensive USB
  // media. Keep it off the UI thread and discard stale results when several
  // mount/resume/picker events arrive close together.
  private volatile int storageRefreshSequence = 0;

  private static final String[] AUDIO_EXTENSIONS = {
      "mp3", "m4a", "m4b", "aac", "flac", "wav", "ogg", "opus",
      "amr", "3gp", "mid", "midi", "mpga"
  };
  private static final String[] VIDEO_EXTENSIONS = {
      "mp4", "mkv", "avi", "mov", "m4v", "webm", "ts", "mpeg",
      "mpg", "vob", "wmv", "flv", "3gp"
  };

  private static final class MediaEntry {
    final String name;
    final String uri;
    final boolean audio;
    final String source;

    MediaEntry(String name, String uri, boolean audio, String source) {
      this.name = name;
      this.uri = uri;
      this.audio = audio;
      this.source = source;
    }

    @Override public String toString() {
      return (audio ? "♫  " : "▶  ") + name + "    ·    " + source;
    }
  }

  private android.content.BroadcastReceiver mediaMountReceiver;

  @Override protected void onStart() {
    super.onStart();
    if (mediaMountReceiver != null) return;
    mediaMountReceiver = new android.content.BroadcastReceiver() {
      @Override public void onReceive(android.content.Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        // Refresh the volume list for mount, eject and removal events. The UI
        // must not keep reporting an ejected USB volume as writable.
        refreshStorageStatus();
        if (!Intent.ACTION_MEDIA_MOUNTED.equals(action)) return;
        boolean enabled = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_AUTO_SCAN, false);
        if (!enabled) return;
        new AlertDialog.Builder(LocalMediaActivity.this)
            .setTitle("检测到新存储设备")
            .setMessage("是否添加并扫描刚插入的 U 盘？系统会先让你选择要授权的设备。")
            .setNegativeButton("稍后", (dialog, which) -> dialog.dismiss())
            .setPositiveButton("选择并扫描", (dialog, which) -> openTreePicker())
            .show();
      }
    };
    android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
    filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
    filter.addAction(Intent.ACTION_MEDIA_EJECT);
    filter.addAction(Intent.ACTION_MEDIA_REMOVED);
    filter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
    filter.addDataScheme("file");
    try { registerReceiver(mediaMountReceiver, filter); }
    catch (Exception e) { mediaMountReceiver = null; android.util.Log.w("MantingDrama", "USB media listener unavailable", e); }
  }

  @Override protected void onStop() {
    if (mediaMountReceiver != null) {
      try { unregisterReceiver(mediaMountReceiver); } catch (Exception ignored) { }
      mediaMountReceiver = null;
    }
    super.onStop();
  }

  @Override protected void onDestroy() {
    // Invalidate any queued volume-status callback before stopping the worker.
    storageRefreshSequence++;
    scanner.shutdownNow();
    super.onDestroy();
  }

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    buildUi();
    refreshStorageStatus();
    boolean forcePicker = getIntent().getBooleanExtra(EXTRA_FORCE_PICKER, false);
    if (forcePicker) {
      status.setText("检测到新存储设备。请选择刚插入的 U 盘或其中的媒体文件夹。");
      openTreePicker();
    } else if (!readTreeUris().isEmpty()) {
      scanAllTrees();
    } else {
      status.setText("还没有添加本地媒体位置。请选择 U 盘或音乐/视频文件夹，应用只会读取你授权的位置。");
    }
  }

  private void buildUi() {
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(dp(22), dp(18), dp(22), dp(18));
    int wallpaper = getSharedPreferences("manting_settings", MODE_PRIVATE).getInt("wallpaper_scene", 0);
    root.setBackground(new MantingWallpaperDrawable(Math.max(0, Math.min(19, wallpaper))));

    TextView title = text("本地媒体中心", 25, true);
    title.setPadding(dp(12), 0, dp(12), 0);
    title.setBackground(MantingThemeComponents.glassSurface(this, 14));
    root.addView(title, new LinearLayout.LayoutParams(-1, dp(46)));
    TextView intro = text("扫描 U 盘和本机文件夹中的音乐、视频。支持 MP3、M4A、MP4 等常见格式。", 14, false);
    intro.setPadding(dp(12), dp(4), dp(12), dp(4));
    intro.setBackground(MantingThemeComponents.glassSurface(this, 14));
    LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, dp(48));
    introParams.topMargin = dp(8);
    root.addView(intro, introParams);

    LinearLayout actions = new LinearLayout(this);
    actions.setOrientation(LinearLayout.HORIZONTAL);
    Button add = button("添加 U 盘 / 文件夹");
    add.setOnClickListener(v -> openTreePicker());
    actions.addView(add, new LinearLayout.LayoutParams(dp(210), dp(44)));
    scanButton = button("重新扫描");
    scanButton.setOnClickListener(v -> scanAllTrees());
    LinearLayout.LayoutParams scanParams = new LinearLayout.LayoutParams(dp(150), dp(44));
    scanParams.leftMargin = dp(10);
    actions.addView(scanButton, scanParams);
    Button manage = button("管理位置");
    manage.setOnClickListener(v -> showAuthorizedLocations());
    LinearLayout.LayoutParams manageParams = new LinearLayout.LayoutParams(dp(130), dp(44));
    manageParams.leftMargin = dp(10);
    actions.addView(manage, manageParams);
    root.addView(actions, new LinearLayout.LayoutParams(-1, dp(54)));

    android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
    android.widget.CheckBox autoScan = new android.widget.CheckBox(this);
    autoScan.setText("插入新 U 盘时提醒我扫描");
    autoScan.setTextColor(0xFFEAF1FF);
    autoScan.setTextSize(14);
    autoScan.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF77B8FF));
    autoScan.setChecked(prefs.getBoolean(KEY_AUTO_SCAN, false));
    autoScan.setOnCheckedChangeListener((v, checked) ->
        prefs.edit().putBoolean(KEY_AUTO_SCAN, checked).apply());
    root.addView(autoScan, new LinearLayout.LayoutParams(-1, dp(42)));

    storageStatus = text("正在检查可用 USB 扩展存储……", 12, false);
    storageStatus.setPadding(dp(12), dp(6), dp(12), dp(6));
    storageStatus.setBackground(MantingThemeComponents.glassSurface(this, 12));
    LinearLayout.LayoutParams storageParams = new LinearLayout.LayoutParams(-1, dp(58));
    storageParams.topMargin = dp(6);
    root.addView(storageStatus, storageParams);

    status = text("等待扫描。", 14, false);
    status.setPadding(dp(12), dp(8), dp(12), dp(8));
    status.setBackground(MantingThemeComponents.glassSurface(this, 12));
    LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, dp(66));
    statusParams.topMargin = dp(6);
    root.addView(status, statusParams);

    list = new ListView(this);
    list.setCacheColorHint(0x00000000);
    list.setBackground(MantingThemeComponents.glassSurface(this, 14));
    list.setDivider(new android.graphics.drawable.ColorDrawable(0x448FA7C9));
    list.setDividerHeight(dp(1));
    list.setChoiceMode(ListView.CHOICE_MODE_NONE);
    adapter = new ArrayAdapter<MediaEntry>(this, android.R.layout.simple_list_item_1, mediaItems) {
      @Override public android.view.View getView(int position, android.view.View convertView,
                                                  android.view.ViewGroup parent) {
        TextView row = (TextView) super.getView(position, convertView, parent);
        row.setTextColor(0xFFF4F7FF);
        row.setTextSize(14);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        row.setMinHeight(dp(46));
        row.setBackground(MantingThemeComponents.glassSurface(LocalMediaActivity.this, 10));
        return row;
      }
    };
    list.setAdapter(adapter);
    list.setOnItemClickListener((parent, view, position, id) -> play(mediaItems.get(position)));
    root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));

    TextView foot = text("选择歌曲或视频即可播放；歌曲和视频会分别组成连续播放列表。拔出 U 盘后，文件会暂时无法访问。", 12, false);
    foot.setPadding(dp(10), dp(8), dp(10), 0);
    foot.setBackground(MantingThemeComponents.glassSurface(this, 12));
    root.addView(foot, new LinearLayout.LayoutParams(-1, dp(42)));
    setContentView(root);
  }

  @Override protected void onResume() {
    super.onResume();
    refreshStorageStatus();
  }

  private void refreshStorageStatus() {
    if (storageStatus == null || isFinishing() || isDestroyed()) return;
    final int request = ++storageRefreshSequence;
    try {
      scanner.execute(() -> {
        final String description = UsbStorageManager.describeVolumes(getApplicationContext());
        main.post(() -> {
          if (request != storageRefreshSequence || storageStatus == null
              || isFinishing() || isDestroyed()) return;
          storageStatus.setText(description);
        });
      });
    } catch (java.util.concurrent.RejectedExecutionException ignored) {
      // The Activity is already shutting down; there is no UI left to refresh.
    }
  }

  private void openTreePicker() {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
    try {
      startActivityForResult(intent, REQUEST_TREE);
    } catch (Exception e) {
      Toast.makeText(this, "系统文件选择器暂不可用。", Toast.LENGTH_LONG).show();
    }
  }

  @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    refreshStorageStatus();
    if (requestCode != REQUEST_TREE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
    Uri tree = data.getData();
    try {
      int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
      getContentResolver().takePersistableUriPermission(tree, flags);
      saveTreeUri(tree.toString());
      scanAllTrees();
    } catch (Exception e) {
      status.setText("系统没有授予持久读取权限。请重新选择 U 盘根目录或媒体文件夹。");
    }
  }

  private List<String> readTreeUris() {
    List<String> result = new ArrayList<>();
    String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_TREES, "[]");
    try {
      JSONArray values = new JSONArray(raw);
      for (int i = 0; i < values.length(); i++) {
        String value = values.optString(i, "");
        if (!value.isEmpty()) result.add(value);
      }
    } catch (Exception ignored) { }
    return result;
  }

  private void saveTreeUri(String value) {
    List<String> values = readTreeUris();
    if (!values.contains(value)) values.add(value);
    JSONArray json = new JSONArray();
    for (String item : values) json.put(item);
    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TREES, json.toString()).apply();
  }

  private void showAuthorizedLocations() {
    List<String> trees = readTreeUris();
    if (trees.isEmpty()) {
      new AlertDialog.Builder(this).setTitle("已授权位置")
          .setMessage("当前没有保存的U盘或文件夹授权。")
          .setPositiveButton("知道了", null).show();
      return;
    }
    String[] labels = new String[trees.size()];
    for (int i = 0; i < trees.size(); i++) {
      Uri uri = Uri.parse(trees.get(i));
      DocumentFile document = DocumentFile.fromTreeUri(this, uri);
      String name = document == null ? null : document.getName();
      labels[i] = (name == null || name.trim().isEmpty() ? "存储位置 " + (i + 1) : name)
          + "  ·  选择以移除";
    }
    new AlertDialog.Builder(this).setTitle("管理已授权位置")
        .setItems(labels, (dialog, which) -> confirmRemoveTree(trees.get(which)))
        .setNegativeButton("关闭", null).show();
  }

  private void confirmRemoveTree(String value) {
    Uri uri = Uri.parse(value);
    DocumentFile document = DocumentFile.fromTreeUri(this, uri);
    String name = document == null || document.getName() == null
        ? "此存储位置" : document.getName();
    new AlertDialog.Builder(this).setTitle("移除授权")
        .setMessage("将从应用媒体库移除“" + name + "”并释放对应文件夹读取授权。不会删除U盘或文件夹中的任何原始文件。")
        .setPositiveButton("移除授权", (dialog, which) -> removeTree(value))
        .setNegativeButton("取消", null).show();
  }

  private void removeTree(String value) {
    List<String> trees = readTreeUris();
    if (!trees.remove(value)) return;
    JSONArray saved = new JSONArray();
    for (String item : trees) saved.put(item);
    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
        .putString(KEY_TREES, saved.toString()).apply();
    refreshStorageStatus();
    Uri target = Uri.parse(value);
    for (android.content.UriPermission permission : getContentResolver().getPersistedUriPermissions()) {
      if (!target.equals(permission.getUri())) continue;
      int flags = 0;
      if (permission.isReadPermission()) flags |= Intent.FLAG_GRANT_READ_URI_PERMISSION;
      if (permission.isWritePermission()) flags |= Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
      if (flags != 0) {
        try { getContentResolver().releasePersistableUriPermission(target, flags); }
        catch (Exception e) { android.util.Log.w("MantingDrama", "Could not release SAF permission", e); }
      }
    }
    if (trees.isEmpty()) {
      mediaItems.clear();
      adapter.notifyDataSetChanged();
      status.setText("已移除全部授权位置。U盘和文件夹内的文件均未删除。可重新添加位置。");
    } else {
      scanAllTrees();
    }
  }

  private void scanAllTrees() {
    if (scanning) return;
    List<String> trees = readTreeUris();
    if (trees.isEmpty()) {
      status.setText("请先选择 U 盘或本机文件夹。");
      openTreePicker();
      return;
    }
    scanning = true;
    scanButton.setEnabled(false);
    status.setText("正在扫描已授权的位置，请勿拔出 U 盘……");
    scanner.execute(() -> {
      List<MediaEntry> found = new ArrayList<>();
      Set<String> seen = new HashSet<>();
      // Some third-party SAF providers can expose the same document through
      // multiple parent entries. Schedule each document URI only once so a
      // cyclic/duplicated tree cannot waste the bounded traversal budget.
      Set<String> scheduledDocuments = new HashSet<>();
      int unavailable = 0;
      int visitedEntries = 0;
      boolean truncated = false;
      boolean visitLimitReached = false;
      boolean pendingLimitReached = false;
      for (String value : trees) {
        if (Thread.currentThread().isInterrupted() || found.size() >= MAX_MEDIA_ITEMS) break;
        if (visitedEntries >= MAX_VISITED_ENTRIES) {
          visitLimitReached = true;
          break;
        }
        try {
          Uri uri = Uri.parse(value);
          DocumentFile root = DocumentFile.fromTreeUri(this, uri);
          if (root == null || !root.canRead()) {
            unavailable++;
            continue;
          }
          String rootName = root.getName();
          String sourceName = rootName == null || rootName.trim().isEmpty()
              ? "本地设备" : rootName;
          ArrayDeque<DocumentFile> pending = new ArrayDeque<>();
          pending.add(root);
          scheduledDocuments.add(root.getUri().toString());
          while (!pending.isEmpty() && found.size() < MAX_MEDIA_ITEMS
              && visitedEntries < MAX_VISITED_ENTRIES
              && !Thread.currentThread().isInterrupted()) {
            DocumentFile current = pending.removeLast();
            visitedEntries++;
            if (current.isDirectory()) {
              // Avoid listFiles(): it materializes every child before our queue cap.
              String currentDocumentId = DocumentsContract.getDocumentId(current.getUri());
              Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                  uri, currentDocumentId);
              try (Cursor children = getContentResolver().query(
                  childrenUri,
                  new String[] { DocumentsContract.Document.COLUMN_DOCUMENT_ID },
                  null, null, null)) {
                if (children != null) {
                  while (children.moveToNext()) {
                    if (Thread.currentThread().isInterrupted()) break;
                    String childDocumentId = children.getString(0);
                    if (childDocumentId == null || childDocumentId.isEmpty()) continue;
                    Uri childUri = DocumentsContract.buildDocumentUriUsingTree(
                        uri, childDocumentId);
                    String childKey = childUri.toString();
                    if (scheduledDocuments.contains(childKey)) continue;
                    if (pending.size() >= MAX_PENDING_ENTRIES) {
                      pendingLimitReached = true;
                      break;
                    }
                    DocumentFile child = DocumentFile.fromSingleUri(this, childUri);
                    if (child == null || !child.canRead()) continue;
                    if (scheduledDocuments.add(childKey)) pending.addLast(child);
                  }
                }
              }
            } else if (current.isFile()) {
              String name = current.getName();
              if (name == null || name.startsWith(".")) continue;
              boolean audio = isAudio(name, current.getType());
              boolean video = isVideo(name, current.getType());
              String itemUri = current.getUri().toString();
              if ((audio || video) && seen.add(itemUri)) {
                found.add(new MediaEntry(name, itemUri, audio, sourceName));
                if (found.size() >= MAX_MEDIA_ITEMS) truncated = true;
              }
            }
          }
          if (!pending.isEmpty() && visitedEntries >= MAX_VISITED_ENTRIES) {
            visitLimitReached = true;
            break;
          }
        } catch (Exception e) {
          unavailable++;
        }
      }
      Collections.sort(found, Comparator.comparing(x -> x.name.toLowerCase(Locale.ROOT)));
      final int failedRoots = unavailable;
      final boolean hitLimit = truncated;
      final boolean hitVisitLimit = visitLimitReached;
      final boolean hitPendingLimit = pendingLimitReached;
      main.post(() -> {
        if (isFinishing() || isDestroyed()) {
          scanning = false;
          return;
        }
        mediaItems.clear();
        mediaItems.addAll(found);
        adapter.notifyDataSetChanged();
        int audioCount = 0, videoCount = 0;
        for (MediaEntry item : found) {
          if (item.audio) audioCount++;
          else videoCount++;
        }
        String summary = "扫描完成：音乐 " + audioCount + " 首，视频 " + videoCount + " 个。";
        if (failedRoots > 0) summary += " 有 " + failedRoots + " 个位置暂时无法读取。";
        if (hitLimit) summary += " 为保护低内存设备，本次最多列出 " + MAX_MEDIA_ITEMS + " 个媒体文件。";
        if (hitVisitLimit) summary += " 本次检查已达到 " + MAX_VISITED_ENTRIES + " 个目录/文件节点上限，请按子文件夹分批扫描。";
        if (hitPendingLimit) summary += " 为保护低内存设备，目录待处理队列达到 " + MAX_PENDING_ENTRIES + " 项上限；如有遗漏，请按子文件夹分批扫描。";
        status.setText(summary);
        refreshStorageStatus();
        scanning = false;
        scanButton.setEnabled(true);
      });
    });
  }

  private static String extension(String name) {
    int dot = name.lastIndexOf('.');
    return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
  }

  private static boolean contains(String[] values, String value) {
    for (String item : values) if (item.equals(value)) return true;
    return false;
  }

  private static boolean isAudio(String name, String mime) {
    return contains(AUDIO_EXTENSIONS, extension(name)) || (mime != null && mime.startsWith("audio/"));
  }

  private static boolean isVideo(String name, String mime) {
    return contains(VIDEO_EXTENSIONS, extension(name)) || (mime != null && mime.startsWith("video/"));
  }

  private void play(MediaEntry item) {
    Intent intent = new Intent(this, PlayerActivity.class);
    intent.putExtra(PlayerActivity.EXTRA_URL, item.uri);
    intent.putExtra(PlayerActivity.EXTRA_TITLE, item.name);
    intent.putExtra("manting_local_media", true);
    JSONArray queue = new JSONArray();
    int startIndex = 0;
    for (MediaEntry candidate : mediaItems) {
      if (candidate.audio == item.audio) {
        if (candidate.uri.equals(item.uri)) startIndex = queue.length();
        JSONObject entry = new JSONObject();
        try {
          entry.put("uri", candidate.uri);
          entry.put("title", candidate.name);
          queue.put(entry);
        } catch (Exception ignored) { }
      }
    }
    File queueFile = new File(getCacheDir(), "manting-playlist-" + System.nanoTime() + ".json");
    try (FileOutputStream output = new FileOutputStream(queueFile)) {
      output.write(queue.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
      intent.putExtra(PlayerActivity.EXTRA_PLAYLIST_FILE, queueFile.getAbsolutePath());
      intent.putExtra(PlayerActivity.EXTRA_START_INDEX, startIndex);
    } catch (Exception e) {
      android.util.Log.w("MantingDrama", "Could not persist local playback queue", e);
      Toast.makeText(this, "播放列表创建失败，将尝试播放当前文件。", Toast.LENGTH_LONG).show();
    }
    if (item.audio) {
      if (!queueFile.isFile()) {
        Toast.makeText(this, "播放列表文件未能创建，暂时无法开始后台播放。", Toast.LENGTH_LONG).show();
        return;
      }
      Intent playback = new Intent(this, MantingPlaybackService.class);
      playback.putExtra(MantingPlaybackService.EXTRA_PLAYLIST_FILE, queueFile.getAbsolutePath());
      playback.putExtra(MantingPlaybackService.EXTRA_START_INDEX, startIndex);
      try {
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(playback);
        else startService(playback);
        Toast.makeText(this, "已开始后台音乐播放，可返回首页使用播放控件。", Toast.LENGTH_SHORT).show();
        finish();
      } catch (Exception e) {
        android.util.Log.e("MantingDrama", "Could not start background audio playback", e);
        Toast.makeText(this, "后台音乐服务启动失败，请重试。", Toast.LENGTH_LONG).show();
      }
    } else {
      startActivity(intent);
    }
  }

  private Button button(String value) {
    Button button = new Button(this);
    button.setText(value);
    button.setTextSize(14);
    button.setTextColor(0xFFFFFFFF);
    button.setAllCaps(false);
    button.setFocusable(true);
    button.setBackground(MantingThemeComponents.focusSurface(this, false, false));
    button.setOnFocusChangeListener((view, focused) ->
        button.setBackground(MantingThemeComponents.focusSurface(this, false, focused)));
    return button;
  }

  private TextView text(String value, int size, boolean bold) {
    TextView view = new TextView(this);
    view.setText(value);
    view.setTextSize(size);
    view.setTextColor(0xFFF1F5FF);
    view.setGravity(Gravity.CENTER_VERTICAL);
    if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
    return view;
  }

  private int dp(float value) {
    return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
  }


}
