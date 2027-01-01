package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.view.WindowManager;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import java.io.File;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
  public static final String EXTRA_URL = "manting_player_url";
  public static final String EXTRA_ROUTES = "manting_player_routes";
  public static final String EXTRA_TITLE = "manting_player_title";
  public static final String EXTRA_PLAYLIST_FILE = "manting_player_playlist_file";
  public static final String EXTRA_START_INDEX = "manting_player_start_index";
  private ExoPlayer player;
  private PlayerView playerView;
  private ArrayList<String> routes;
  private int routeIndex=0;
  private boolean routeReadyRecorded=false;
  private android.content.SharedPreferences routeHealth;
  private android.content.SharedPreferences playbackProgress;
  private String playbackKey="";
  private long resumePositionMs=0L;
  private boolean playbackEnded=false;
  private ArrayList<MediaItem> playlistItems;
  private int playlistStartIndex=0;
  private int lastPlaylistIndex=-1;
  private static Cache playbackCache;
  private static synchronized Cache getPlaybackCache(android.content.Context context) {
    if (playbackCache == null) {
      android.content.Context app = context.getApplicationContext();
      File dir = UsbStorageManager.getPreferredCacheDirectory(app, "manting_media_cache");
      // Keep cache bounded for the projector's limited RAM/storage; removable USB is preferred.
      playbackCache = new SimpleCache(dir, new LeastRecentlyUsedCacheEvictor(48L * 1024L * 1024L), new StandaloneDatabaseProvider(app));
    }
    return playbackCache;
  }

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    routes=getIntent().getStringArrayListExtra(EXTRA_ROUTES);
    if(routes==null)routes=new ArrayList<>();
    if(routes.isEmpty()){
      String url=getIntent().getStringExtra(EXTRA_URL);
      if(url!=null)routes.add(url);
    }
    loadPlaylistFromCacheFile();
    routeHealth=getSharedPreferences("manting_route_health",MODE_PRIVATE);
    playbackProgress=getSharedPreferences("manting_playback_progress",MODE_PRIVATE);
    String contentTitle=getIntent().getStringExtra(EXTRA_TITLE);
    playbackKey=routeKey("content:"+(contentTitle==null||contentTitle.isEmpty()?(routes.isEmpty()?"unknown":routes.get(0)):contentTitle));
    resumePositionMs=playbackProgress.getLong(playbackKey,0L);
    for(String route:routes){
      String scheme = route == null ? "" : android.net.Uri.parse(route).getScheme();
      if(route==null||!("https".equalsIgnoreCase(scheme)||"content".equalsIgnoreCase(scheme)||"file".equalsIgnoreCase(scheme))){
        Toast.makeText(this,"播放地址无效或不安全",Toast.LENGTH_LONG).show();finish();return;
      }
    }
    sortRoutesByLocalReliability();
    if(routes.isEmpty()){Toast.makeText(this,"没有经过授权和播放核验的线路",Toast.LENGTH_LONG).show();finish();return;}
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.BLACK);
    playerView=new PlayerView(this);
    playerView.setUseController(true);
    playerView.setControllerAutoShow(true);
    root.addView(playerView, new LinearLayout.LayoutParams(-1, 0, 1f));
    LinearLayout actions = new LinearLayout(this);
    actions.setGravity(Gravity.CENTER_VERTICAL);
    actions.setPadding(dp(8), dp(3), dp(8), dp(3));
    actions.setBackgroundColor(0xFF171426);
    Button queueButton = new Button(this);
    queueButton.setText("播放队列");
    queueButton.setAllCaps(false);
    queueButton.setTextColor(Color.WHITE);
    queueButton.setOnClickListener(v -> showPlaybackQueue());
    actions.addView(queueButton, new LinearLayout.LayoutParams(0, dp(44), 1f));
    Button routeButton = new Button(this);
    routeButton.setText("播放线路");
    routeButton.setAllCaps(false);
    routeButton.setTextColor(Color.WHITE);
    routeButton.setOnClickListener(v -> showRoutePicker());
    actions.addView(routeButton, new LinearLayout.LayoutParams(0, dp(44), 1f));
    root.addView(actions, new LinearLayout.LayoutParams(-1, dp(50)));
    setContentView(root);
    DefaultLoadControl loadControl=new DefaultLoadControl.Builder()
      .setBufferDurationsMs(5000,15000,1500,2500)
      .setTargetBufferBytes(6*1024*1024)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build();
    OkHttpDataSource.Factory httpFactory = new OkHttpDataSource.Factory(ProxySettings.createClient(this))
      .setUserAgent("MantingDrama/2.4");
    // DefaultDataSource resolves user-authorized SAF content:// and file:// items, while OkHttp handles HTTPS routes.
    androidx.media3.datasource.DataSource.Factory defaultDataSourceFactory =
      new androidx.media3.datasource.DefaultDataSource.Factory(this, httpFactory);
    CacheDataSource.Factory cacheFactory = new CacheDataSource.Factory()
      .setCache(getPlaybackCache(this))
      .setUpstreamDataSourceFactory(defaultDataSourceFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
    player=new ExoPlayer.Builder(this)
      .setLoadControl(loadControl)
      .setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this).setDataSourceFactory(cacheFactory))
      .build();
    playerView.setPlayer(player);
    player.addListener(new Player.Listener(){
      @Override public void onPlaybackStateChanged(int state) {
        if(state==Player.STATE_READY && !routeReadyRecorded){
          recordRouteResult(true);
          routeReadyRecorded=true;
        }
        if(state==Player.STATE_ENDED){
          playbackEnded=true;
          clearPlaybackPosition();
        }
      }
      @Override public void onMediaItemTransition(MediaItem mediaItem, int reason) {
        if (mediaItem != null && mediaItem.mediaMetadata.title != null) {
          playbackKey = routeKey("content:" + mediaItem.mediaMetadata.title.toString());
        }
        if (player != null) {
          int index = player.getCurrentMediaItemIndex();
          if (lastPlaylistIndex != index) {
            if (lastPlaylistIndex >= 0 || index != playlistStartIndex) resumePositionMs = 0L;
            lastPlaylistIndex = index;
          }
        }
      }
      @Override public void onPositionDiscontinuity(Player.PositionInfo oldPosition,Player.PositionInfo newPosition,int reason) {
        if(reason==Player.DISCONTINUITY_REASON_SEEK)resumePositionMs=newPosition.positionMs;
      }
      @Override public void onPlayerError(PlaybackException error) {
        if(player!=null)resumePositionMs=Math.max(resumePositionMs,player.getCurrentPosition());
        savePlaybackPosition();
        recordRouteResult(false);
        if(routeIndex+1<routes.size()){
          routeIndex++;
          Toast.makeText(PlayerActivity.this,"当前线路失败，正在切换已核验备用线路 "+(routeIndex+1)+"/"+routes.size(),Toast.LENGTH_LONG).show();
          playCurrentRoute();
        }else{
          Toast.makeText(PlayerActivity.this,"播放失败：请检查文件是否仍可读取，以及媒体格式/编码是否受设备支持。",Toast.LENGTH_LONG).show();
        }
      }
    });
    setTitle(getIntent().getStringExtra(EXTRA_TITLE));
    playerView.requestFocus();
    playCurrentRoute();
  }
  private void loadPlaylistFromCacheFile() {
    String path = getIntent().getStringExtra(EXTRA_PLAYLIST_FILE);
    if (path == null || path.isEmpty()) return;
    File queueFile = null;
    boolean safeToDelete = false;
    try {
      File cacheRoot = getCacheDir().getCanonicalFile();
      queueFile = new File(path).getCanonicalFile();
      String rootPath = cacheRoot.getPath() + File.separator;
      if (!queueFile.getPath().startsWith(rootPath)) return;
      safeToDelete = true;
      if (queueFile.length() > 2L * 1024L * 1024L) {
        android.util.Log.w("MantingDrama", "Rejected oversized playback queue cache file");
        return;
      }
      java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
      try (java.io.FileInputStream input = new java.io.FileInputStream(queueFile)) {
        byte[] buffer = new byte[8192];
        int count;
        long totalBytes = 0L;
        while ((count = input.read(buffer)) != -1) {
          totalBytes += count;
          if (totalBytes > 2L * 1024L * 1024L) {
            throw new java.io.IOException("Playback queue exceeded 2 MiB while reading");
          }
          bytes.write(buffer, 0, count);
        }
      }
      org.json.JSONArray entries = new org.json.JSONArray(
          new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
      playlistItems = new ArrayList<>();
      for (int i = 0; i < entries.length(); i++) {
        org.json.JSONObject entry = entries.optJSONObject(i);
        if (entry == null) continue;
        String itemUri = entry.optString("uri", "");
        String itemScheme = itemUri.isEmpty() ? "" : android.net.Uri.parse(itemUri).getScheme();
        if (itemUri.isEmpty() || !("https".equalsIgnoreCase(itemScheme)
            || "content".equalsIgnoreCase(itemScheme) || "file".equalsIgnoreCase(itemScheme))) continue;
        String itemTitle = entry.optString("title", "本地媒体");
        androidx.media3.common.MediaMetadata metadata =
            new androidx.media3.common.MediaMetadata.Builder().setTitle(itemTitle).build();
        playlistItems.add(new MediaItem.Builder().setUri(itemUri).setMediaMetadata(metadata).build());
      }
      playlistStartIndex = Math.max(0, Math.min(
          getIntent().getIntExtra(EXTRA_START_INDEX, 0), playlistItems.size() - 1));
      if (playlistItems.isEmpty()) playlistItems = null;
    } catch (Exception e) {
      android.util.Log.w("MantingDrama", "Local playback queue could not be loaded", e);
      playlistItems = null;
    } finally {
      if (safeToDelete && queueFile != null && queueFile.exists()) queueFile.delete();
    }
  }


  private int dp(float value) {
    return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private String queueItemLabel(int index) {
    MediaItem item = player.getMediaItemAt(index);
    CharSequence title = item.mediaMetadata.title;
    String name = title == null || title.length() == 0
        ? (item.localConfiguration == null || item.localConfiguration.uri == null
            ? "媒体项目" : item.localConfiguration.uri.toString())
        : title.toString();
    if (name.length() > 70) name = name.substring(0, 67) + "...";
    return (index == player.getCurrentMediaItemIndex() ? "▶  " : "") + (index + 1) + ". " + name;
  }

  private void showPlaybackQueue() {
    if (player == null || player.getMediaItemCount() == 0) {
      Toast.makeText(this, "当前没有播放队列", Toast.LENGTH_SHORT).show();
      return;
    }
    ListView list = new ListView(this);
    list.setBackgroundColor(0xFF171426);
    list.setCacheColorHint(Color.TRANSPARENT);
    ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1) {
      @Override public android.view.View getView(int position, android.view.View convertView, android.view.ViewGroup parent) {
        android.view.View row = super.getView(position, convertView, parent);
        ((android.widget.TextView) row).setTextColor(Color.WHITE);
        ((android.widget.TextView) row).setTextSize(14);
        ((android.widget.TextView) row).setPadding(dp(14), dp(10), dp(14), dp(10));
        return row;
      }
    };
    for (int i = 0; i < player.getMediaItemCount(); i++) adapter.add(queueItemLabel(i));
    list.setAdapter(adapter);
    AlertDialog dialog = new AlertDialog.Builder(this)
        .setTitle("播放队列 · 点击播放，长按移除")
        .setView(list)
        .setNegativeButton("关闭", null)
        .create();
    list.setOnItemClickListener((parent, view, position, id) -> {
      if (player != null && position < player.getMediaItemCount()) {
        player.seekToDefaultPosition(position);
        player.play();
        dialog.dismiss();
      }
    });
    list.setOnItemLongClickListener((parent, view, position, id) -> {
      if (player == null) return true;
      final int selectedIndex = position;
      String[] actions = {"上移一位", "下移一位", "从队列移除"};
      new AlertDialog.Builder(this).setTitle(queueItemLabel(selectedIndex))
          .setItems(actions, (actionDialog, action) -> {
            if (player == null || selectedIndex >= player.getMediaItemCount()) return;
            if (action == 0 && selectedIndex > 0) {
              player.moveMediaItem(selectedIndex, selectedIndex - 1);
            } else if (action == 1 && selectedIndex < player.getMediaItemCount() - 1) {
              player.moveMediaItem(selectedIndex, selectedIndex + 1);
            } else if (action == 2) {
              if (player.getMediaItemCount() <= 1) {
                Toast.makeText(this, "至少保留一项播放内容", Toast.LENGTH_SHORT).show();
                return;
              }
              new AlertDialog.Builder(this).setTitle("移除队列项目")
                  .setMessage("只从当前播放队列移除该项目，不会删除本地文件。")
                  .setPositiveButton("移除", (confirm, which) -> {
                    if (player != null && selectedIndex < player.getMediaItemCount()) {
                      player.removeMediaItem(selectedIndex);
                      refreshQueueAdapter(adapter);
                    }
                  }).setNegativeButton("取消", null).show();
              return;
            }
            refreshQueueAdapter(adapter);
          }).setNegativeButton("取消", null).show();
      return true;
    });
    dialog.show();
    dialog.getWindow().setLayout(
        Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(760)),
        Math.min(getResources().getDisplayMetrics().heightPixels - dp(100), dp(520)));
  }

  private void refreshQueueAdapter(ArrayAdapter<String> adapter) {
    if (player == null) return;
    adapter.clear();
    for (int i = 0; i < player.getMediaItemCount(); i++) adapter.add(queueItemLabel(i));
    adapter.notifyDataSetChanged();
  }

  private void showRoutePicker() {
    if (routes == null || routes.isEmpty()) return;
    String[] labels = new String[routes.size()];
    for (int i = 0; i < routes.size(); i++) {
      String host;
      try { host = android.net.Uri.parse(routes.get(i)).getHost(); }
      catch (Exception ignored) { host = ""; }
      labels[i] = "线路 " + (i + 1) + (i == routeIndex ? "（当前）" : "")
          + (host == null || host.isEmpty() ? "" : " · " + host);
    }
    new AlertDialog.Builder(this).setTitle("选择播放线路")
        .setItems(labels, (dialog, which) -> {
          if (which == routeIndex || player == null) return;
          resumePositionMs = Math.max(0L, player.getCurrentPosition());
          routeIndex = which;
          playCurrentRoute();
        }).setNegativeButton("取消", null).show();
  }

  private String routeKey(String url) {
    try {
      byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      StringBuilder out=new StringBuilder();
      for(byte b:digest)out.append(String.format(java.util.Locale.US,"%02x",b));
      return out.toString();
    } catch(Exception ignored) { return Integer.toHexString(url.hashCode()); }
  }
  private void sortRoutesByLocalReliability() {
    android.content.SharedPreferences stats=getSharedPreferences("manting_route_health",MODE_PRIVATE);
    java.util.Collections.sort(routes,(a,b)->{
      long at=stats.getLong(routeKey(a)+"_ok",0),af=stats.getLong(routeKey(a)+"_fail",0);
      long bt=stats.getLong(routeKey(b)+"_ok",0),bf=stats.getLong(routeKey(b)+"_fail",0);
      double as=(at+af)==0?0.5:(double)at/(at+af);
      double bs=(bt+bf)==0?0.5:(double)bt/(bt+bf);
      return Double.compare(bs,as);
    });
  }
  private void recordRouteResult(boolean success) {
    if(routeHealth==null||routeIndex<0||routeIndex>=routes.size())return;
    String key=routeKey(routes.get(routeIndex));
    String field=key+(success?"_ok":"_fail");
    routeHealth.edit().putLong(field,routeHealth.getLong(field,0)+1).apply();
  }
  private void savePlaybackPosition(){
    if(player==null||playbackProgress==null||playbackKey.isEmpty()||playbackEnded)return;
    long position=Math.max(resumePositionMs,player.getCurrentPosition());
    if(position>5000L){resumePositionMs=position;playbackProgress.edit().putLong(playbackKey,position).apply();}
  }
  private void clearPlaybackPosition(){
    if(playbackProgress!=null&&!playbackKey.isEmpty())playbackProgress.edit().remove(playbackKey).apply();
    resumePositionMs=0L;
  }
  private void playCurrentRoute(){
    if(player==null||routeIndex<0||routeIndex>=routes.size())return;
    routeReadyRecorded=false;
    if (playlistItems != null && !playlistItems.isEmpty()) {
      player.setMediaItems(playlistItems, playlistStartIndex, resumePositionMs);
    } else {
      player.setMediaItem(MediaItem.fromUri(routes.get(routeIndex)), resumePositionMs);
    }
    player.prepare();
    player.play();
    if(resumePositionMs>5000L)Toast.makeText(this,"已从上次观看进度继续",Toast.LENGTH_SHORT).show();
  }
  @Override protected void onStart(){super.onStart();if(player!=null&&!playbackEnded)player.play();}
  @Override protected void onStop(){savePlaybackPosition();super.onStop();if(player!=null)player.pause();}
  @Override protected void onDestroy(){savePlaybackPosition();if(playerView!=null)playerView.setPlayer(null);if(player!=null){player.release();player=null;}super.onDestroy();}
}
