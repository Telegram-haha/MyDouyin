package com.manting.drama;

import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/** Shared audio playback service. MediaSession keeps playback alive when Activities leave. */
@UnstableApi
public final class MantingPlaybackService extends MediaSessionService {
  public static final String EXTRA_PLAYLIST_FILE = "manting_service_playlist_file";
  public static final String EXTRA_START_INDEX = "manting_service_start_index";
  private static final String TAG = "MantingPlayback";
  private ExoPlayer player;
  private MediaSession mediaSession;

  @Override public void onCreate() {
    super.onCreate();
    DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
        .setBufferDurationsMs(5000, 15000, 1500, 2500)
        .setTargetBufferBytes(6 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build();
    OkHttpDataSource.Factory httpFactory =
        new OkHttpDataSource.Factory(ProxySettings.createClient(this))
            .setUserAgent("MantingDrama/2.7.1");
    DefaultDataSource.Factory dataSourceFactory =
        new DefaultDataSource.Factory(this, httpFactory);
    player = new ExoPlayer.Builder(this)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(new DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory))
        .build();
    player.setAudioAttributes(new AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build(), true);
    player.setHandleAudioBecomingNoisy(true);
    mediaSession = new MediaSession.Builder(this, player).build();
  }

  @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
    return mediaSession;
  }

  @Override public int onStartCommand(Intent intent, int flags, int startId) {
    int result = super.onStartCommand(intent, flags, startId);
    if (intent != null && intent.hasExtra(EXTRA_PLAYLIST_FILE)) {
      loadPlaylist(intent.getStringExtra(EXTRA_PLAYLIST_FILE),
          intent.getIntExtra(EXTRA_START_INDEX, 0));
    }
    return result;
  }

  private void loadPlaylist(String path, int requestedIndex) {
    if (player == null || path == null || path.isEmpty()) return;
    File queueFile = null;
    boolean safeToDelete = false;
    try {
      File cacheRoot = getCacheDir().getCanonicalFile();
      queueFile = new File(path).getCanonicalFile();
      String rootPath = cacheRoot.getPath() + File.separator;
      if (!queueFile.getPath().startsWith(rootPath) || !queueFile.isFile()) {
        Log.w(TAG, "Rejected playlist file outside app cache");
        return;
      }
      safeToDelete = true;
      if (queueFile.length() > 2L * 1024L * 1024L) {
        Log.w(TAG, "Rejected oversized audio playlist cache file");
        return;
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (FileInputStream input = new FileInputStream(queueFile)) {
        byte[] buffer = new byte[8192];
        int count;
        long totalBytes = 0L;
        while ((count = input.read(buffer)) != -1) {
          totalBytes += count;
          if (totalBytes > 2L * 1024L * 1024L) {
            throw new java.io.IOException("Audio playlist exceeded 2 MiB while reading");
          }
          bytes.write(buffer, 0, count);
        }
      }
      JSONArray entries = new JSONArray(
          new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
      List<MediaItem> items = new ArrayList<>();
      for (int i = 0; i < entries.length(); i++) {
        JSONObject entry = entries.optJSONObject(i);
        if (entry == null) continue;
        String value = entry.optString("uri", "");
        String scheme = value.isEmpty() ? "" : Uri.parse(value).getScheme();
        if (value.isEmpty() || !("content".equalsIgnoreCase(scheme)
            || "file".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) continue;
        String title = entry.optString("title", "本地音乐");
        MediaMetadata metadata = new MediaMetadata.Builder().setTitle(title).build();
        items.add(new MediaItem.Builder().setUri(value).setMediaMetadata(metadata).build());
      }
      if (items.isEmpty()) {
        Log.w(TAG, "No valid audio items in playlist");
        return;
      }
      int startIndex = Math.max(0, Math.min(requestedIndex, items.size() - 1));
      player.setMediaItems(items, startIndex, C.TIME_UNSET);
      player.prepare();
      player.play();
    } catch (Exception e) {
      Log.e(TAG, "Unable to load local audio playlist", e);
    } finally {
      if (safeToDelete && queueFile != null && queueFile.exists() && !queueFile.delete()) {
        Log.w(TAG, "Could not remove consumed playlist cache file");
      }
    }
  }

  @Override public void onTaskRemoved(Intent rootIntent) {
    if (player == null || !player.getPlayWhenReady()) stopSelf();
  }

  @Override public void onDestroy() {
    if (mediaSession != null) {
      mediaSession.release();
      mediaSession = null;
    }
    if (player != null) {
      player.release();
      player = null;
    }
    super.onDestroy();
  }
}
