package com.manting.drama;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.MediaController;
import android.widget.VideoView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.FrameLayout.LayoutParams;
import android.net.Uri;
import java.util.ArrayList;

/** Lightweight player with bounded retry and local VOD resume state. */
public class PlaybackActivity extends Activity {
  private static final long PROGRESS_INTERVAL_MS = 5000L;
  private final ArrayList<String> backupUrlSets = new ArrayList<>();
  private final ArrayList<String> candidateUrls = new ArrayList<>();
  private int candidateIndex = 0;
  private VideoView video;
  private TextView channelLabel;
  private final ArrayList<String> urls = new ArrayList<>();
  private final ArrayList<String> titles = new ArrayList<>();
  private final ArrayList<String> contentIds = new ArrayList<>();
  private final ArrayList<String> contentTypes = new ArrayList<>();
  private final Handler main = new Handler(Looper.getMainLooper());
  private int index = 0;
  private int resumePosition = 0;
  private String contentId = "";
  private boolean liveContent = false;
  private boolean resumeAfterPause = false;
  private Runnable progressTask;
  private Runnable retryTask;

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);

    ArrayList<String> incomingUrls = getIntent().getStringArrayListExtra("urls");
    ArrayList<String> incomingTitles = getIntent().getStringArrayListExtra("titles");
    ArrayList<String> incomingIds = getIntent().getStringArrayListExtra("content_ids");
    ArrayList<String> incomingTypes = getIntent().getStringArrayListExtra("content_types");
    if (incomingUrls != null) urls.addAll(incomingUrls);
    if (incomingTitles != null) titles.addAll(incomingTitles);
    if (incomingIds != null) contentIds.addAll(incomingIds);
    if (incomingTypes != null) contentTypes.addAll(incomingTypes);
    ArrayList<String> incomingBackupSets = getIntent().getStringArrayListExtra("backup_url_sets");
    if (incomingBackupSets != null) backupUrlSets.addAll(incomingBackupSets);

    if (urls.isEmpty()) {
      String url = getIntent().getStringExtra("url");
      if (url != null) urls.add(url);
      titles.add(getIntent().getStringExtra("title") == null ? "曼婷专享港剧" : getIntent().getStringExtra("title"));
      contentIds.add(getIntent().getStringExtra("content_id") == null ? "" : getIntent().getStringExtra("content_id"));
      contentTypes.add(getIntent().getStringExtra("content_type") == null ? "" : getIntent().getStringExtra("content_type"));
    }

    index = getIntent().getIntExtra("index", 0);
    if (index < 0 || index >= urls.size()) index = 0;
    if (urls.isEmpty() || !valid(urls.get(index))) { finish(); return; }
    updateCurrentContentState();

    String module = getIntent().getStringExtra("module");
    if (RuntimeModuleManager.LIVE.equals(module) || RuntimeModuleManager.VOD.equals(module))
      RuntimeModuleManager.activate(this, module);
    ResourceGovernor.get(this).setPlaybackActive(true);
    PreloadScheduler.cancelAll();

    FrameLayout root = new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    video = new VideoView(this);
    root.addView(video, new LayoutParams(-1, -1));
    channelLabel = new TextView(this);
    channelLabel.setTextColor(Color.WHITE);
    channelLabel.setTextSize(16);
    channelLabel.setPadding(20, 12, 20, 12);
    channelLabel.setBackgroundColor(0x99000000);
    root.addView(channelLabel, new LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
    setContentView(root);

    MediaController controls = new MediaController(this);
    controls.setAnchorView(video);
    video.setMediaController(controls);
    playCurrent();
    video.requestFocus();
  }

  private boolean valid(String url) {
    return url != null && url.startsWith("https://");
  }

  private void updateCurrentContentState() {
    contentId = index < contentIds.size() ? contentIds.get(index) : "";
    String type = index < contentTypes.size() ? contentTypes.get(index) : "";
    liveContent = "live".equals(type);
    if (contentTypes.isEmpty() && RuntimeModuleManager.LIVE.equals(getIntent().getStringExtra("module")))
      liveContent = true;
    candidateUrls.clear();
    candidateIndex = 0;
    if (index < urls.size() && valid(urls.get(index))) candidateUrls.add(urls.get(index));
    if (index < backupUrlSets.size()) {
      try {
        org.json.JSONArray backups = new org.json.JSONArray(backupUrlSets.get(index));
        for (int i = 0; i < backups.length(); i++) {
          org.json.JSONObject route = backups.optJSONObject(i);
          if (route == null) continue;
          String backup = route.optString("url", "");
          String sourceType = route.optString("sourceType", "");
          boolean routeVerified = route.optBoolean("freeVerified", false)
              && route.optBoolean("licenseVerified", false)
              && route.optBoolean("regionVerified", false)
              && route.optBoolean("regionAllowed", false)
              && route.optBoolean("playableVerified", false)
              && ("direct_stream".equals(sourceType) || "authorized_stream".equals(sourceType));
          if (routeVerified && valid(backup) && !candidateUrls.contains(backup))
            candidateUrls.add(backup);
        }
      } catch (org.json.JSONException ignored) { }
    }
    resumePosition = 0;
    if (!liveContent && !contentId.isEmpty()) {
      resumePosition = getSharedPreferences("manting_playback", MODE_PRIVATE)
          .getInt(progressKey(), 0);
    }
  }

  private String progressKey() { return "position_" + contentId; }

  private void playCurrent() {
    if (video == null || urls.isEmpty()) return;
    if (candidateUrls.isEmpty()) {
      Toast.makeText(this, "该频道源无效", Toast.LENGTH_SHORT).show();
      return;
    }
    final String url = candidateUrls.get(candidateIndex);
    String title = index < titles.size() ? titles.get(index) : "频道";
    channelLabel.setText(title);

    video.setOnPreparedListener(mp -> {
      Log.i("MantingPlaybackTest", "MANTING_STREAM_PREPARED title=" + title);
      mp.setScreenOnWhilePlaying(true);
      if (!liveContent && resumePosition > 5000) video.seekTo(resumePosition);
      video.start();
      scheduleProgressSave();
    });
    video.setOnErrorListener((mp, what, extra) -> {
      Log.e("MantingPlaybackTest", "MANTING_STREAM_ERROR what=" + what + " extra=" + extra + " title=" + title);
      if (candidateIndex + 1 < candidateUrls.size()) {
        candidateIndex++;
        final String backup = candidateUrls.get(candidateIndex);
        channelLabel.setText(title + "  · 正在切换备用线路 " + candidateIndex + "/" + (candidateUrls.size() - 1));
        if (retryTask != null) main.removeCallbacks(retryTask);
        retryTask = () -> {
          if (video != null && index < urls.size() && valid(backup))
            video.setVideoURI(Uri.parse(backup));
        };
        main.postDelayed(retryTask, 800L);
      } else {
        Toast.makeText(this, "主线路及已配置备用线路均无法播放，请检查网络或稍后重试", Toast.LENGTH_LONG).show();
      }
      return true;
    });
    video.setOnCompletionListener(mp -> {
      if (!liveContent && !contentId.isEmpty())
        getSharedPreferences("manting_playback", MODE_PRIVATE).edit().remove(progressKey()).apply();
    });
    video.setOnInfoListener((mp, what, extra) -> {
      if (what == 3) Log.i("MantingPlaybackTest", "MANTING_STREAM_RENDERED title=" + title);
      return false;
    });
    video.setVideoURI(Uri.parse(url));
  }

  private void scheduleProgressSave() {
    if (progressTask != null) main.removeCallbacks(progressTask);
    progressTask = new Runnable() {
      @Override public void run() {
        saveProgress();
        if (video != null && video.isPlaying()) main.postDelayed(this, PROGRESS_INTERVAL_MS);
      }
    };
    main.postDelayed(progressTask, PROGRESS_INTERVAL_MS);
  }

  private void saveProgress() {
    if (liveContent || contentId.isEmpty() || video == null) return;
    try {
      int position = video.getCurrentPosition();
      int duration = video.getDuration();
      if (duration > 0 && position >= duration - 10000) {
        getSharedPreferences("manting_playback", MODE_PRIVATE).edit().remove(progressKey()).apply();
      } else if (position > 0) {
        getSharedPreferences("manting_playback", MODE_PRIVATE).edit().putInt(progressKey(), position).apply();
      }
    } catch (IllegalStateException ignored) { }
  }

  private void changeChannel(int step) {
    if (urls.size() < 2 || video == null) return;
    saveProgress();
    if (progressTask != null) main.removeCallbacks(progressTask);
    if (retryTask != null) main.removeCallbacks(retryTask);
    index = (index + step + urls.size()) % urls.size();
    updateCurrentContentState();
    video.stopPlayback();
    playCurrent();
  }

  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_CHANNEL_UP || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
      changeChannel(-1); return true;
    }
    if (keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
      changeChannel(1); return true;
    }
    if (video != null) {
      if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
        if (video.isPlaying()) video.pause(); else video.start();
        return true;
      }
      if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) { video.start(); return true; }
      if (keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) { video.pause(); return true; }
    }
    return super.onKeyDown(keyCode, event);
  }

  @Override protected void onPause() {
    if (progressTask != null) main.removeCallbacks(progressTask);
    saveProgress();
    if (video != null && video.isPlaying()) {
      resumeAfterPause = true;
      video.pause();
    }
    super.onPause();
  }

  @Override protected void onResume() {
    super.onResume();
    if (resumeAfterPause && video != null) {
      resumeAfterPause = false;
      video.start();
      scheduleProgressSave();
    }
  }

  @Override protected void onDestroy() {
    if (progressTask != null) main.removeCallbacks(progressTask);
    if (retryTask != null) main.removeCallbacks(retryTask);
    saveProgress();
    if (video != null) {
      video.stopPlayback();
      video = null;
    }
    ResourceGovernor.get(this).setPlaybackActive(false);
    super.onDestroy();
  }
}
