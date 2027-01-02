package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;
import org.json.JSONArray;
import org.json.JSONObject;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends Activity {
  private static final String CATALOG_URL = "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-hk-drama/MantingDrama/catalog/catalog.json";
  private boolean adultCategoryEnabled = false;
  private static final String PREFS = "manting_settings";
  private static final String CACHE_KEY = "catalog_json";
  private static final String WALL_KEY = "wallpaper";
  private static final String THEME_KEY = "theme_style";
  private static final String WALL_SCENE_KEY = "wallpaper_scene";
  private static final String[] WALL_NAMES = {"月光淡紫"};
  private static final int[][] WALL_COLORS = {
    {Color.rgb(34,22,58), Color.rgb(91,62,126), Color.rgb(174,145,207)}
  };
  private LinearLayout sideNav, page, categoryRow, libraryList, rootView, ownerPanelCard, homeContent, librarySection;
  private TextView libraryHeading, pageTitleView;
  private EditText search;
  private TextView statusTitle, statusBody, selectedNav, syncLabel, wifiStatusView, clockStatusView;
  private boolean useReferenceWallpaper = true;
  private String currentCategory = "首页";
  private JSONArray catalogItems = new JSONArray();
  private JSONArray catalogCategories = new JSONArray();
  private JSONArray hotRecommendations = new JSONArray();
  private JSONObject featuredPanel = new JSONObject();
  private JSONObject adConfig = new JSONObject();
  private LinearLayout adSlotView;
  private TextView adTitleView, adBodyView;
  private LinearLayout hotRow;
  private LinearLayout sourceResultList;
  private JSONArray importedChannels = new JSONArray();
  private JSONArray importedSites = new JSONArray();
  private JSONArray importedPrograms = new JSONArray();
  private ImageView featuredImageView;
  private TextView featuredTitleView, featuredBodyView;
  private final String[] defaultNav = {"首页","音乐","电视直播","CCTV中央台","香港地方台","地方台","点播影视","数据源","搜索","收藏","观看记录","本地媒体","互联网","设置"};
  private final String[] defaultCategories = {"港剧","日剧","韩剧","泰剧","国产剧","电影","动漫","综艺","短剧","音乐"};
  private int wallpaperIndex = 0;
  private int themeIndex = 0;
  private int panel = Color.rgb(91,58,91);
  private int panel2 = Color.rgb(124,79,117);
  private int fg = Color.rgb(255,247,251);
  private int muted = Color.rgb(239,205,222);
  private int accent = Color.rgb(222,137,168);
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Runnable homeStatusTicker = new Runnable() {
    @Override public void run() {
      updateHomeStatus();
      main.postDelayed(this, 60_000L);
    }
  };

  private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
  private int pxToDp(float value) { return (int)(value / getResources().getDisplayMetrics().density + 0.5f); }
  private boolean isHttpUrl(String value) { return value != null && (value.startsWith("https://") || value.startsWith("http://")); }
  private int bg() { return WALL_COLORS[themeIndex][0]; }
  private void applyThemePalette(){
    panel=Color.rgb(76,52,103);
    panel2=Color.rgb(111,82,143);
    fg=Color.rgb(255,249,255);
    muted=Color.rgb(220,202,239);
    accent=Color.rgb(194,157,232);
  }
  // Build trigger: wallpaper verifier now accepts configurable glass alpha.
  // Shared frosted-glass surface. 20% translucency means a mostly opaque
  // lavender-tinted pane so text remains readable over the wallpaper.
  private android.graphics.drawable.Drawable glassSurface(int radius){
    return MantingThemeComponents.glassSurface(this, radius);
  }
  private GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
  }
  private TextView label(String value, int size, boolean bold, int color) {
    TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
    t.setGravity(Gravity.CENTER_VERTICAL); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
  }
  private void focusStyle(View v, boolean selected) {
    v.setBackground(focusDrawable(selected, false));
    v.setFocusable(true);
    v.setClickable(true);
    v.setOnFocusChangeListener((view, focused) -> {
      view.setBackground(focusDrawable(selected, focused));
      view.setScaleX(focused ? 1.035f : 1f);
      view.setScaleY(focused ? 1.035f : 1f);
      view.setElevation(focused ? dp(8) : 0);
      if (focused) view.playSoundEffect(android.view.SoundEffectConstants.CLICK);
    });
  }
  private android.graphics.drawable.Drawable focusDrawable(boolean selected, boolean focused) {
    return MantingThemeComponents.focusSurface(this, selected, focused);
  }

  // The approved reference uses a dark plum rail with only the active/focused
  // row shown as a glowing pill; inactive rows stay visually quiet.
  private void navItemStyle(TextView item, boolean selected) {
    item.setFocusable(true);
    item.setClickable(true);
    item.setBackground(selected ? navPill(false) : new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    item.setOnFocusChangeListener((view, focused) -> {
      if (focused || selected) view.setBackground(navPill(focused));
      else view.setBackgroundColor(Color.TRANSPARENT);
      if (focused) view.playSoundEffect(android.view.SoundEffectConstants.CLICK);
    });
  }

  private android.graphics.drawable.Drawable navPill(boolean focused) {
    GradientDrawable pill = new GradientDrawable();
    pill.setColor(focused ? 0xCC8154E8 : 0x995D39C8);
    pill.setCornerRadius(dp(18));
    pill.setStroke(dp(1), focused ? 0xFFE5D5FF : 0xBBBE9CFF);
    return pill;
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    android.content.SharedPreferences settings=getSharedPreferences(PREFS, MODE_PRIVATE);
    themeIndex=0;
    settings.edit().putInt(THEME_KEY,0).remove("custom_wallpaper_uri").apply();
    // One-time migration: show the user's newly approved high-resolution moonlit
    // heroine as the default after upgrade, while keeping the wallpaper picker available.
    if (!settings.getBoolean("approved_wallpaper_default_v1", false)) {
      settings.edit().remove(WALL_SCENE_KEY).remove(WALL_KEY)
          .remove("custom_wallpaper_uri")
          .putBoolean("approved_wallpaper_default_v1", true).apply();
    }
    wallpaperIndex=Math.max(0,Math.min(19,settings.getInt(WALL_SCENE_KEY,settings.getInt(WALL_KEY,0))));
    useReferenceWallpaper = !settings.contains(WALL_SCENE_KEY) && !settings.contains(WALL_KEY);
    applyThemePalette();
    try{android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);importedChannels=new JSONArray(p.getString("source_live_parsed","[]"));importedSites=new JSONArray(p.getString("source_vod_parsed","[]"));importedPrograms=new JSONArray(p.getString("source_epg_parsed","[]"));}catch(Exception ignored){}
    String cached = getSharedPreferences(PREFS, MODE_PRIVATE).getString(CACHE_KEY, "");
    if (!cached.isEmpty()) parseCatalog(cached, false);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    buildShell();
    refreshCatalog(false);
    scheduleMusicHealthCheck();
  }

  private android.content.BroadcastReceiver localMediaReceiver;
  private LanControlServer lanControlServer;
  private ListenableFuture<MediaController> musicControllerFuture;
  private MediaController musicController;
  private TextView musicTitleView, musicSourceView, musicToggleView, musicTimeView, musicCoverPlaceholder;
  private ImageView musicArtworkView;
  private SeekBar musicProgressBar;
  private boolean userSeekingMusic;
  private final Runnable musicProgressTicker = new Runnable() {
    @Override public void run() {
      updateMusicProgress();
      if (musicController != null) main.postDelayed(this, 1000L);
    }
  };
  private final Player.Listener homeMusicListener = new Player.Listener() {
    @Override public void onMediaMetadataChanged(MediaMetadata metadata) { updateMusicPanel(); }
    @Override public void onMediaItemTransition(androidx.media3.common.MediaItem item, int reason) { updateMusicPanel(); }
    @Override public void onIsPlayingChanged(boolean isPlaying) { updateMusicPanel(); }
    @Override public void onPlaybackStateChanged(int state) { updateMusicPanel(); }
  };

  @Override protected void onStart() {
    super.onStart();
    connectMusicController();
    main.removeCallbacks(musicProgressTicker);
    main.post(musicProgressTicker);
    main.removeCallbacks(homeStatusTicker);
    updateHomeStatus();
    main.postDelayed(homeStatusTicker, 60_000L);
    startLanControlServer();
    if (localMediaReceiver != null) return;
    localMediaReceiver = new android.content.BroadcastReceiver() {
      @Override public void onReceive(android.content.Context context, Intent intent) {
        if (!Intent.ACTION_MEDIA_MOUNTED.equals(intent.getAction())) return;
        android.content.SharedPreferences prefs = getSharedPreferences(LocalMediaActivity.PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean("auto_scan_on_mount", false)) return;
        new AlertDialog.Builder(MainActivity.this)
            .setTitle("检测到新存储设备")
            .setMessage("是否打开本地媒体中心，选择并扫描刚插入的 U 盘？")
            .setNegativeButton("稍后", (dialog, which) -> dialog.dismiss())
            .setPositiveButton("选择并扫描", (dialog, which) -> openLocalMedia(true))
            .show();
      }
    };
    android.content.IntentFilter filter = new android.content.IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
    filter.addDataScheme("file");
    try { registerReceiver(localMediaReceiver, filter); }
    catch (Exception e) { localMediaReceiver = null; android.util.Log.w("MantingDrama", "USB mount listener unavailable", e); }
  }

  @Override protected void onStop() {
    disconnectMusicController();
    main.removeCallbacks(musicProgressTicker);
    main.removeCallbacks(homeStatusTicker);
    if (lanControlServer != null) lanControlServer.stop();
    if (localMediaReceiver != null) {
      try { unregisterReceiver(localMediaReceiver); } catch (Exception ignored) { }
      localMediaReceiver = null;
    }
    super.onStop();
  }


  private void connectMusicController() {
    if (musicController != null || musicControllerFuture != null) return;
    SessionToken token = new SessionToken(this,
        new android.content.ComponentName(this, MantingPlaybackService.class));
    ListenableFuture<MediaController> future =
        new MediaController.Builder(this, token).buildAsync();
    musicControllerFuture = future;
    future.addListener(() -> {
      try {
        MediaController controller = future.get();
        if (musicControllerFuture != future || isFinishing() || isDestroyed()) {
          MediaController.releaseFuture(future);
          return;
        }
        musicController = controller;
        musicController.addListener(homeMusicListener);
        main.removeCallbacks(musicProgressTicker);
        main.post(musicProgressTicker);
        updateMusicPanel();
      } catch (Exception e) {
        android.util.Log.w("MantingDrama", "Home media controller connection failed", e);
        if (musicControllerFuture == future) musicControllerFuture = null;
        MediaController.releaseFuture(future);
        if (musicSourceView != null) musicSourceView.setText("来源：后台播放器未连接");
      }
    }, command -> main.post(command));
  }

  private void disconnectMusicController() {
    if (musicController != null) {
      musicController.removeListener(homeMusicListener);
      musicController = null;
    }
    if (musicControllerFuture != null) {
      MediaController.releaseFuture(musicControllerFuture);
      musicControllerFuture = null;
    }
  }

  private void updateMusicPanel() {
    if (musicController == null) return;
    MediaMetadata metadata = musicController.getMediaMetadata();
    CharSequence title = metadata.title;
    CharSequence artist = metadata.artist;
    updateMusicArtwork(metadata.artworkData);
    if (musicTitleView != null) {
      musicTitleView.setText(title == null || title.length() == 0 ? "暂无播放曲目" : title);
    }
    if (musicSourceView != null) {
      String source = artist == null || artist.length() == 0 ? "本地媒体" : artist.toString();
      musicSourceView.setText("来源：" + source + (musicController.isPlaying() ? " · 正在播放" : " · 已暂停"));
    }
    if (musicToggleView != null) musicToggleView.setText(musicController.isPlaying() ? "暂停" : "播放");
    updateMusicProgress();
  }

  private void updateMusicArtwork(byte[] artworkData) {
    if (musicArtworkView == null || musicCoverPlaceholder == null) return;
    android.graphics.Bitmap bitmap = null;
    if (artworkData != null && artworkData.length > 0 && artworkData.length <= 8 * 1024 * 1024) {
      try {
        android.graphics.BitmapFactory.Options bounds = new android.graphics.BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(artworkData, 0, artworkData.length, bounds);
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
          int sample = 1;
          while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) sample *= 2;
          android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
          options.inSampleSize = sample;
          bitmap = android.graphics.BitmapFactory.decodeByteArray(
              artworkData, 0, artworkData.length, options);
        }
      } catch (RuntimeException e) {
        android.util.Log.w("MantingDrama", "Could not decode embedded music artwork", e);
      }
    }
    if (bitmap != null) {
      musicArtworkView.setImageBitmap(bitmap);
      musicArtworkView.setVisibility(View.VISIBLE);
      musicCoverPlaceholder.setVisibility(View.GONE);
      musicArtworkView.setContentDescription("当前歌曲专辑封面");
    } else {
      musicArtworkView.setImageDrawable(null);
      musicArtworkView.setVisibility(View.GONE);
      musicCoverPlaceholder.setVisibility(View.VISIBLE);
      musicArtworkView.setContentDescription("暂无专辑封面");
    }
  }

  private void updateMusicProgress() {
    if (musicController == null || musicProgressBar == null || musicTimeView == null) return;
    long duration = musicController.getDuration();
    long position = musicController.getCurrentPosition();
    if (duration <= 0 || duration == androidx.media3.common.C.TIME_UNSET) {
      musicProgressBar.setEnabled(false);
      musicProgressBar.setProgress(0);
      musicTimeView.setText(formatMusicTime(position) + " / --:--");
      return;
    }
    musicProgressBar.setEnabled(true);
    if (!userSeekingMusic) {
      musicProgressBar.setProgress((int) Math.min(1000L, Math.max(0L, position * 1000L / duration)));
    }
    musicTimeView.setText(formatMusicTime(position) + " / " + formatMusicTime(duration));
  }

  private String formatMusicTime(long millis) {
    long seconds = Math.max(0L, millis / 1000L);
    return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L);
  }

  private void showHomePlaybackQueue() {
    if (musicController == null || musicController.getMediaItemCount() == 0) {
      openLocalMedia(false);
      return;
    }
    ArrayList<String> labels = new ArrayList<>();
    for (int i = 0; i < musicController.getMediaItemCount(); i++) {
      androidx.media3.common.MediaItem item = musicController.getMediaItemAt(i);
      CharSequence title = item.mediaMetadata.title;
      String name = title == null ? "本地音乐" : title.toString();
      labels.add((i == musicController.getCurrentMediaItemIndex() ? "▶  " : "") + (i + 1) + ". " + name);
    }
    new AlertDialog.Builder(this).setTitle("音乐播放队列")
        .setItems(labels.toArray(new String[0]), (dialog, which) -> {
          if (musicController != null) {
            musicController.seekToDefaultPosition(which);
            musicController.play();
          }
        }).setNegativeButton("关闭", null).show();
  }

  private void updateHomeStatus() {
    if (wifiStatusView != null) {
      String networkStatus;
      try {
        android.net.ConnectivityManager manager =
            (android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        android.net.NetworkInfo network = manager == null ? null : manager.getActiveNetworkInfo();
        if (network == null || !network.isConnected()) {
          networkStatus = "Wi-Fi 未连接";
        } else {
          networkStatus = network.getType() == android.net.ConnectivityManager.TYPE_WIFI
              ? "Wi-Fi 已连接" : "网络已连接";
        }
      } catch (Exception e) {
        networkStatus = "网络状态未知";
      }
      // Keep the approved compact status glyph; expose connection details to accessibility
      // instead of replacing it with long text that wraps on 1080p TV layouts.
      wifiStatusView.setText("⌁");
      wifiStatusView.setContentDescription(networkStatus);
    }
    if (clockStatusView != null) {
      clockStatusView.setText(new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
          .format(new java.util.Date()));
    }
  }

  private void openLocalMedia(boolean forcePicker) {
    Intent intent = new Intent(this, LocalMediaActivity.class);
    intent.putExtra(LocalMediaActivity.EXTRA_FORCE_PICKER, forcePicker);
    startActivity(intent);
  }

  private android.graphics.drawable.Drawable wallpaperWithScrim(android.graphics.drawable.Drawable base) {
    GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0x10100B2A, 0x33101943});
    return new android.graphics.drawable.LayerDrawable(
        new android.graphics.drawable.Drawable[]{base, shade});
  }

  private void applyBuiltInWallpaper() {
    if (rootView == null) return;
    android.graphics.drawable.Drawable base = useReferenceWallpaper
        ? getResources().getDrawable(R.drawable.moon_heroine)
        : new MantingWallpaperDrawable(wallpaperIndex);
    rootView.setBackground(wallpaperWithScrim(base));
  }

  private void buildShell() {
    rootView = new LinearLayout(this); rootView.setOrientation(LinearLayout.HORIZONTAL);
    applyBuiltInWallpaper();
    rootView.setPadding(dp(14),dp(12),dp(14),dp(12));
    sideNav = new LinearLayout(this); sideNav.setOrientation(LinearLayout.VERTICAL);
    sideNav.setPadding(dp(10),dp(10),dp(10),dp(10));
    GradientDrawable railBackground = shape(0xB516123E,18);
    railBackground.setStroke(dp(1),0x668F79D7);
    sideNav.setBackground(railBackground);
    // Match the reference rail's approximately 16.6% screen-width footprint.
    int railWidth = Math.max(dp(150), Math.round(getResources().getDisplayMetrics().widthPixels * 0.166f) - dp(14));
    rootView.addView(sideNav,new LinearLayout.LayoutParams(railWidth,-1));
    LinearLayout brand = new LinearLayout(this); brand.setOrientation(LinearLayout.HORIZONTAL); brand.setGravity(Gravity.CENTER_VERTICAL);
    brand.setPadding(dp(8),dp(8),dp(4),dp(20));
    TextView lotus = label("✿",40,true,Color.rgb(224,190,255)); lotus.setGravity(Gravity.CENTER);
    brand.addView(lotus,new LinearLayout.LayoutParams(dp(48),dp(48)));
    TextView brandName=label("曼婷专享港剧",23,true,fg); brandName.setGravity(Gravity.CENTER_VERTICAL);
    brand.addView(brandName,new LinearLayout.LayoutParams(0,dp(48),1f));
    sideNav.addView(brand);
    ScrollView navScroll=new ScrollView(this); LinearLayout navList=new LinearLayout(this); navList.setOrientation(LinearLayout.VERTICAL); navScroll.addView(navList);
    sideNav.addView(navScroll,new LinearLayout.LayoutParams(-1,0,1));
    for(String item:defaultNav){
      if(item.equals("AV")&&!adultCategoryEnabled)continue;
      TextView b=label(navGlyph(item)+"   "+item,22,item.equals(currentCategory),fg); b.setPadding(dp(14),0,dp(8),0);
      navItemStyle(b,item.equals(currentCategory)); b.setOnClickListener(v->selectNav(item));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50)); lp.bottomMargin=dp(5); navList.addView(b,lp);
      if(item.equals(currentCategory)) selectedNav=b;
    }
    page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(20),dp(4),dp(4),dp(4));
    rootView.addView(page,new LinearLayout.LayoutParams(0,-1,1));
    buildTopBar();
    // Reserve the upper hero area shown in the approved 1536×864 reference.
    View heroSpacer = new View(this);
    page.addView(heroSpacer, new LinearLayout.LayoutParams(-1,
        Math.round(getResources().getDisplayMetrics().heightPixels * 0.278f)));
    ScrollView scroll=new ScrollView(this); LinearLayout body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(0,dp(10),0,dp(18)); scroll.addView(body);
    page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    homeContent = new LinearLayout(this);
    homeContent.setOrientation(LinearLayout.VERTICAL);
    body.addView(homeContent);
    buildHomeShortcutSection(homeContent);
    buildMusicAndTrending(homeContent);

    librarySection = new LinearLayout(this);
    librarySection.setOrientation(LinearLayout.VERTICAL);
    buildLibrarySection(librarySection);
    boolean home = "首页".equals(currentCategory);
    homeContent.setVisibility(home ? View.VISIBLE : View.GONE);
    librarySection.setVisibility(home ? View.GONE : View.VISIBLE);
    body.addView(librarySection);

    TextView author = label("✿ 作者：穆青", 14, true, muted);
    author.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
    LinearLayout.LayoutParams authorLp = new LinearLayout.LayoutParams(-1, dp(24));
    authorLp.topMargin = dp(2);
    page.addView(author, authorLp);
    setContentView(rootView); if(selectedNav!=null) selectedNav.requestFocus();
  }
  private void rebuildNavigation(){
    if(sideNav==null)return;
    for(int i=0;i<sideNav.getChildCount();i++)if(sideNav.getChildAt(i) instanceof ScrollView){
      ScrollView sc=(ScrollView)sideNav.getChildAt(i);LinearLayout list=(LinearLayout)sc.getChildAt(0);list.removeAllViews();selectedNav=null;
      for(String item:defaultNav){if(item.equals("AV")&&!adultCategoryEnabled)continue;
        TextView b=label(navGlyph(item)+"   "+item,22,item.equals(currentCategory),fg);b.setPadding(dp(14),0,dp(8),0);navItemStyle(b,item.equals(currentCategory));b.setOnClickListener(v->selectNav(item));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.bottomMargin=dp(5);list.addView(b,lp);if(item.equals(currentCategory))selectedNav=b;
      }
    }
  }
  private String navGlyph(String s){
    if(s.equals("首页"))return "⌂";
    if(s.equals("音乐"))return "♫";
    if(s.equals("电视直播"))return "▣";
    if(s.equals("CCTV中央台"))return "TV";
    if(s.equals("香港地方台"))return "✿";
    if(s.equals("地方台"))return "⌖";
    if(s.equals("点播影视"))return "◉";
    if(s.equals("数据源"))return "▤";
    if(s.equals("搜索"))return "⌕";
    if(s.equals("收藏"))return "★";
    if(s.equals("观看记录"))return "◷";
    if(s.equals("本地媒体"))return "▰";
    if(s.equals("互联网"))return "◎";
    if(s.equals("设置"))return "⚙";
    return "•";
  }

  private void buildTopBar(){
    LinearLayout top=new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    pageTitleView=label("发现好剧",23,true,fg);
    top.addView(pageTitleView,new LinearLayout.LayoutParams(0,dp(52),1));

    search=new EditText(this);
    search.setSingleLine(true); search.setTextSize(14); search.setTextColor(fg); search.setHintTextColor(muted);
    search.setHint("搜索剧名、演员或关键词");
    search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    search.setPadding(dp(14),0,dp(14),0);
    search.setBackground(shape(panel2,22));
    LinearLayout.LayoutParams searchLp=new LinearLayout.LayoutParams(dp(220),dp(42));
    searchLp.leftMargin=dp(8);
    top.addView(search,searchLp);

    syncLabel=label("↻ 更新片库",12,true,fg);
    syncLabel.setGravity(Gravity.CENTER);
    syncLabel.setFocusable(true); syncLabel.setClickable(true);
    focusStyle(syncLabel,false);
    syncLabel.setOnClickListener(v->refreshCatalog(true));
    LinearLayout.LayoutParams syncLp=new LinearLayout.LayoutParams(dp(88),dp(42));
    syncLp.leftMargin=dp(6);
    top.addView(syncLabel,syncLp);

    wifiStatusView=label("Wi-Fi 检测中",12,true,muted);
    wifiStatusView.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams wifiLp=new LinearLayout.LayoutParams(dp(88),dp(42));
    wifiLp.leftMargin=dp(6);
    top.addView(wifiStatusView,wifiLp);

    clockStatusView=label("--:--",16,true,fg);
    clockStatusView.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams clockLp=new LinearLayout.LayoutParams(dp(54),dp(42));
    clockLp.leftMargin=dp(4);
    top.addView(clockStatusView,clockLp);

    TextView settings=label("⚙ 设置",13,true,fg);
    settings.setGravity(Gravity.CENTER);
    settings.setFocusable(true); settings.setClickable(true);
    focusStyle(settings,false);
    settings.setOnClickListener(v->showSettings());
    LinearLayout.LayoutParams settingsLp=new LinearLayout.LayoutParams(dp(72),dp(42));
    settingsLp.leftMargin=dp(4);
    top.addView(settings,settingsLp);

    boolean home = "首页".equals(currentCategory);
    pageTitleView.setVisibility(home ? View.INVISIBLE : View.VISIBLE);
    search.setVisibility(home ? View.GONE : View.VISIBLE);
    syncLabel.setVisibility(home ? View.GONE : View.VISIBLE);
    wifiStatusView.setText("⌁");
    wifiStatusView.setTextSize(28);
    wifiStatusView.setGravity(Gravity.CENTER);
    wifiStatusView.setContentDescription("网络状态");
    wifiStatusView.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));
    clockStatusView.setTextSize(20);
    settings.setText("⚙");
    settings.setTextSize(28);
    settings.setBackground(shape(0x885E49A8,24));
    settings.setLayoutParams(new LinearLayout.LayoutParams(dp(44),dp(44)));
    page.addView(top);
    search.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int st,int c,int a){}
      public void onTextChanged(CharSequence s,int st,int before,int count){renderLibrary();}
      public void afterTextChanged(Editable e){}
    });
  }

  // Approved reference layout: five large home shortcuts, separate from the genre filters.
  private void buildHomeShortcutSection(LinearLayout body){
    LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
    String[][] items={{"🎞","点播影视","点播影视"},{"▣","电视直播","电视直播"},{"♫","音乐","音乐"},{"★","收藏","收藏"},{"◷","观看历史","观看记录"}};
    for(String[] item:items){
      LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);
      card.setPadding(dp(6),dp(8),dp(6),dp(8));card.setBackground(glassSurface(16));card.setFocusable(true);card.setClickable(true);
      TextView glyph=label(item[0],54,true,fg);glyph.setGravity(Gravity.CENTER);card.addView(glyph,new LinearLayout.LayoutParams(-1,dp(88)));
      TextView caption=label(item[1],26,true,fg);caption.setGravity(Gravity.CENTER);card.addView(caption,new LinearLayout.LayoutParams(-1,dp(48)));
      focusStyle(card,false);card.setOnClickListener(v->selectNav(item[2]));
      int shortcutHeight = Math.round(getResources().getDisplayMetrics().heightPixels * 0.166f);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,shortcutHeight,1f);lp.rightMargin=dp(10);row.addView(card,lp);
    }
    int shortcutHeight = Math.round(getResources().getDisplayMetrics().heightPixels * 0.166f);
    LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,shortcutHeight);rp.bottomMargin=dp(14);body.addView(row,rp);
  }


  // Home layout: music player and poster-first trending shelf.
  private void scheduleMusicHealthCheck(){
    try{
      Constraints constraints=new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
      PeriodicWorkRequest request=new PeriodicWorkRequest.Builder(MusicHealthWorker.class,1,java.util.concurrent.TimeUnit.DAYS)
        .setConstraints(constraints).build();
      WorkManager.getInstance(getApplicationContext()).enqueueUniquePeriodicWork(
        "manting_music_health_daily",ExistingPeriodicWorkPolicy.KEEP,request);
    }catch(Exception e){
      getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("music_health_status","schedule_error").apply();
      android.util.Log.w("MantingDrama","Daily music health check could not be scheduled",e);
    }
  }

  private void showMusicHealthStatus(){
    android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);
    long last=p.getLong("music_health_last_check",0L);
    int checked=p.getInt("music_health_checked_count",0);
    int reachable=p.getInt("music_health_http_reachable_count",p.getInt("music_health_available_count",0));
    int failed=p.getInt("music_health_failed_count",0);
    String message;
    if(last<=0){
      message="schedule_error".equals(p.getString("music_health_status",""))
        ?"后台每日检查暂时无法安排，请检查系统后台任务权限并重新打开应用。"
        :"已安排每日周期检查（需要设备联网并由系统调度执行）。目前没有通过免费、合法授权和可播放性核验的音乐来源，因此不会展示未经核验的歌曲。";
    }else{
      String when=java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(last));
      message="上次检查："+when+"\n核验来源："+checked+"\nHTTP可访问（未实播）："+reachable+"\n不可访问："+failed+"\n实际音频解码/播放核验：未完成；此结果不代表曲目可播放。"+
        (checked==0?"\n目前没有符合免费与合法授权条件的音乐来源，不会展示歌曲。":"");
    }
    showInfo("免费音乐源健康检查",message);
  }

  private void buildMusicAndTrending(LinearLayout body){
    // Two separate frosted-glass panels, side by side exactly like the approved
    // home reference: player at left, vertical poster shelf at right.
    LinearLayout surface = new LinearLayout(this);
    surface.setOrientation(LinearLayout.HORIZONTAL);
    surface.setGravity(Gravity.CENTER_VERTICAL);

    LinearLayout music = new LinearLayout(this);
    music.setOrientation(LinearLayout.VERTICAL);
    music.setGravity(Gravity.CENTER_VERTICAL);
    music.setPadding(dp(16), dp(12), dp(14), dp(10));
    music.setBackground(glassSurface(20));
    LinearLayout musicHeader = new LinearLayout(this);
    musicHeader.setGravity(Gravity.CENTER_VERTICAL);
    musicHeader.addView(label("♫  正在播放", 22, true, fg), new LinearLayout.LayoutParams(0, dp(28), 1f));
    TextView play = label("来源状态", 13, true, fg);
    play.setGravity(Gravity.CENTER);
    play.setPadding(dp(10), dp(6), dp(10), dp(6));
    focusStyle(play, false);
    play.setOnClickListener(v -> showMusicHealthStatus());
    musicHeader.addView(play);
    music.addView(musicHeader);
    LinearLayout details = new LinearLayout(this);
    details.setOrientation(LinearLayout.HORIZONTAL);
    details.setGravity(Gravity.CENTER_VERTICAL);
    FrameLayout coverFrame = new FrameLayout(this);
    GradientDrawable emptyCover = new GradientDrawable();
    emptyCover.setShape(GradientDrawable.OVAL);
    emptyCover.setColor(0x553C3654);
    emptyCover.setStroke(dp(1), 0x887F78A9);
    coverFrame.setBackground(emptyCover);
    coverFrame.setClipToOutline(true);
    musicArtworkView = new ImageView(this);
    musicArtworkView.setScaleType(ImageView.ScaleType.CENTER_CROP);
    musicArtworkView.setVisibility(View.GONE);
    musicCoverPlaceholder = label("暂无\n封面", 13, true, muted);
    musicCoverPlaceholder.setGravity(Gravity.CENTER);
    musicCoverPlaceholder.setContentDescription("暂无专辑封面");
    coverFrame.addView(musicArtworkView,
        new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    coverFrame.addView(musicCoverPlaceholder,
        new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    int coverSize = Math.round(getResources().getDisplayMetrics().heightPixels * 0.175f);
    LinearLayout.LayoutParams coverLp = new LinearLayout.LayoutParams(coverSize, coverSize);
    details.addView(coverFrame, coverLp);
    LinearLayout song = new LinearLayout(this);
    song.setOrientation(LinearLayout.VERTICAL);
    song.setPadding(dp(12), 0, 0, 0);
    musicTitleView = label("暂无播放曲目", 29, true, fg);
    musicSourceView = label("来源：等待播放", 20, false, muted);
    song.addView(musicTitleView);
    song.addView(musicSourceView);
    song.addView(label("后台播放由媒体会话保持", 12, false, muted));
    details.addView(song, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout.LayoutParams detailLp = new LinearLayout.LayoutParams(-1, coverSize);
    detailLp.topMargin = dp(8);
    music.addView(details, detailLp);

    LinearLayout controls = new LinearLayout(this);
    controls.setGravity(Gravity.CENTER_VERTICAL);
    String[] controlLabels = {"上一首", "暂停", "下一首", "播放列表"};
    String[] controlGlyphs = {"⏮", "Ⅱ", "⏭", "☷"};
    for (int controlIndex = 0; controlIndex < controlLabels.length; controlIndex++) {
      String control = controlLabels[controlIndex];
      TextView button = label(controlGlyphs[controlIndex], 28, true, fg);
      button.setContentDescription(control);
      button.setGravity(Gravity.CENTER);
      button.setPadding(dp(8), dp(8), dp(8), dp(8));
      focusStyle(button, false);
      if ("暂停".equals(control)) musicToggleView = button;
      button.setOnClickListener(v -> {
        if ("播放列表".equals(control)) showHomePlaybackQueue();
        else if (musicController == null) {
          connectMusicController();
          Toast.makeText(this, "正在连接后台播放器；如尚未播放，请先从本地媒体中心选择音乐。", Toast.LENGTH_SHORT).show();
        } else if ("上一首".equals(control)) musicController.seekToPreviousMediaItem();
        else if ("下一首".equals(control)) musicController.seekToNextMediaItem();
        else if (musicController.isPlaying()) musicController.pause();
        else musicController.play();
      });
      LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(54), 1f);
      bp.rightMargin = dp(4);
      controls.addView(button, bp);
    }
    LinearLayout progressRow = new LinearLayout(this);
    progressRow.setGravity(Gravity.CENTER_VERTICAL);
    musicTimeView = label("00:00 / 00:00", 12, false, muted);
    musicTimeView.setGravity(Gravity.CENTER);
    musicTimeView.setMinWidth(dp(94));
    musicProgressBar = new SeekBar(this);
    musicProgressBar.setMax(1000);
    musicProgressBar.setContentDescription("音乐播放进度");
    musicProgressBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) { }
      @Override public void onStartTrackingTouch(SeekBar bar) { userSeekingMusic = true; }
      @Override public void onStopTrackingTouch(SeekBar bar) {
        userSeekingMusic = false;
        if (musicController != null) {
          long duration = musicController.getDuration();
          if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET) {
            musicController.seekTo((duration * bar.getProgress()) / 1000L);
          }
        }
      }
    });
    progressRow.addView(musicProgressBar, new LinearLayout.LayoutParams(0, dp(22), 1f));
    progressRow.addView(musicTimeView);
    LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(-1, dp(28));
    progressLp.topMargin = dp(8);
    music.addView(progressRow, progressLp);

    LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(-1, dp(58));
    controlsLp.topMargin = dp(8);
    music.addView(controls, controlsLp);

    LinearLayout trending = new LinearLayout(this);
    trending.setOrientation(LinearLayout.VERTICAL);
    trending.setPadding(dp(14), dp(8), dp(10), dp(8));
    trending.setBackground(glassSurface(20));
    LinearLayout heading = new LinearLayout(this);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    heading.addView(label("🔥  热门推荐", 22, true, fg), new LinearLayout.LayoutParams(0, dp(32), 1f));
    TextView more = label("更多 ›", 16, true, fg);
    more.setGravity(Gravity.CENTER);
    more.setFocusable(true); more.setClickable(true);
    more.setOnClickListener(v -> showVodCategoryPicker());
    heading.addView(more);
    trending.addView(heading);
    hotRow = new LinearLayout(this);
    hotRow.setOrientation(LinearLayout.HORIZONTAL);
    HorizontalScrollView hs = new HorizontalScrollView(this);
    hs.setHorizontalScrollBarEnabled(false);
    hs.addView(hotRow);
    int panelHeight = Math.round(getResources().getDisplayMetrics().heightPixels * 0.42f);
    int posterHeight = Math.max(dp(180), panelHeight - dp(92));
    trending.addView(hs, new LinearLayout.LayoutParams(-1, posterHeight));

    LinearLayout.LayoutParams musicPanelLp =
        new LinearLayout.LayoutParams(0, panelHeight, 0.75f);
    musicPanelLp.rightMargin = dp(8);
    surface.addView(music, musicPanelLp);
    surface.addView(trending, new LinearLayout.LayoutParams(0, panelHeight, 1.0f));
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, panelHeight);
    rp.bottomMargin = dp(12);
    body.addView(surface, rp);
    renderTrending();
  }
  private GradientDrawable glassShape(int color,int radius){
    GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),0x55FFFFFF);return d;
  }
  private void buildSourceManager(LinearLayout body){
    TextView h=label("接口管理",19,true,fg);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(38));hp.topMargin=dp(24);body.addView(h,hp);
    body.addView(label("三个地址直接放在首页底部，可编辑、保存并单独测试。",12,false,muted));
    String[] names={"影视数据源接口（TVBox JSON）","电视直播源接口（M3U）","EPG 电子节目单接口（XMLTV）"};
    String[] keys={"source_vod","source_live","source_epg"};
    for(int i=0;i<names.length;i++){
      final String key=keys[i];LinearLayout card=new LinearLayout(this);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(14),dp(8),dp(12),dp(8));card.setBackground(glassShape(0xD9233555,14));
      TextView name=label(names[i],14,true,fg);card.addView(name,new LinearLayout.LayoutParams(0,dp(42),1));
      TextView edit=label("编辑 / 测试",12,true,Color.WHITE);edit.setGravity(Gravity.CENTER);edit.setPadding(dp(12),dp(8),dp(12),dp(8));edit.setBackground(glassShape(0xCC397DBB,12));edit.setFocusable(true);edit.setClickable(true);edit.setOnClickListener(v->showSingleSourceDialog(key,names[key.equals("source_vod")?0:key.equals("source_live")?1:2]));card.addView(edit);
      LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(58));cp.topMargin=dp(8);body.addView(card,cp);
      String saved=getSharedPreferences(PREFS,MODE_PRIVATE).getString(key,"");
      if(!saved.isEmpty()){TextView value=label(saved,10,false,muted);value.setSingleLine(true);value.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);body.addView(value);}
    }
    sourceResultList=new LinearLayout(this);sourceResultList.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams resultsLp=new LinearLayout.LayoutParams(-1,-2);resultsLp.topMargin=dp(10);body.addView(sourceResultList,resultsLp);
    renderImportedSources();
  }
  private void renderImportedSources(){
    if(sourceResultList==null)return;sourceResultList.removeAllViews();
    addSourceHeader("已导入的 TVBox 站点",importedSites.length());
    for(int i=0;i<importedSites.length();i++){JSONObject o=importedSites.optJSONObject(i);if(o==null)continue;final JSONObject site=o;TextView t=label("▣  "+o.optString("name","未命名站点")+"  ·  "+o.optString("type","")+"\n"+o.optString("api","")+"\n点击浏览（标准 MacCMS JSON API）",12,true,fg);t.setPadding(dp(12),dp(8),dp(12),dp(8));t.setBackground(glassShape(0xAA4C526F,12));t.setFocusable(true);t.setClickable(true);t.setOnClickListener(v->browseCmsSite(site));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(5);sourceResultList.addView(t,p);}
    addSourceHeader("M3U 直播频道（播放前确认授权）",importedChannels.length());
    for(int i=0;i<importedChannels.length();i++){JSONObject o=importedChannels.optJSONObject(i);if(o==null)continue;final String name=o.optString("name","频道"),url=o.optString("url","");String epg=findProgramForChannel(o);TextView t=label("▶  "+name+"   ·   "+o.optString("group","未分组")+"\\n"+(epg.isEmpty()?"暂无匹配节目单":"正在播出/节目单："+epg),13,true,fg);t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setBackground(glassShape(0xAA3D6270,12));t.setFocusable(true);t.setClickable(true);t.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("播放前确认").setMessage("请确认你拥有该频道的合法观看权限，且该来源允许在当前地区播放。").setNegativeButton("取消",null).setPositiveButton("我有权观看",(d,w)->{Intent play=new Intent(this,PlayerActivity.class);play.putExtra(PlayerActivity.EXTRA_URL,url);play.putExtra(PlayerActivity.EXTRA_TITLE,name);startActivity(play);}).show());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(5);sourceResultList.addView(t,p);}
    addSourceHeader("EPG 节目单（最多展示前 30 条）",importedPrograms.length());
    for(int i=0;i<Math.min(importedPrograms.length(),30);i++){
      JSONObject o=importedPrograms.optJSONObject(i);
      if(o!=null)sourceResultList.addView(label(o.optString("channel","")+" · "+formatEpgRange(o)+" · "+o.optString("title",""),12,false,muted));
    }
  }
  private String cmsEndpoint(String api,String query){
    String base=api.trim();if(base.isEmpty())return "";
    if(base.contains("?"))return base+(base.endsWith("?")||base.endsWith("&")?"":"&")+query;
    return base+"?"+query;
  }
  private void browseCmsSite(JSONObject site){
    String api=site.optString("api","").trim();
    if(!isHttpUrl(api)){showInfo("暂不支持","该站点不是 HTTPS JSON API，或需要 TVBox 专有爬虫/扩展。");return;}
    EditText q=new EditText(this);q.setSingleLine(true);q.setHint("输入影视名称；留空加载最新内容");
    new AlertDialog.Builder(this).setTitle(site.optString("name","影视站点"))
      .setMessage("当前内置兼容模式支持标准 MacCMS JSON API 的列表、搜索及基础播放地址解析。")
      .setView(q).setNegativeButton("取消",null)
      .setPositiveButton("搜索 / 加载",(d,w)->loadCmsList(site,q.getText().toString().trim())).show();
  }
  private void loadCmsList(JSONObject site,String keyword){
    String api=site.optString("api","").trim();String query="ac=list&pg=1&limit=30";
    if(!keyword.isEmpty())query+="&wd="+Uri.encode(keyword);
    fetchCmsJson(cmsEndpoint(api,query),data->{
      JSONArray rows=data.optJSONArray("list");if(rows==null&&data.optJSONObject("data")!=null)rows=data.optJSONObject("data").optJSONArray("list");
      if(rows==null){showInfo("接口格式不兼容","该接口没有返回标准 MacCMS list 数组。可能需要专有爬虫或其他协议。");return;}
      JSONArray found=rows;
      String[] names=new String[found.length()];
      for(int i=0;i<found.length();i++){JSONObject item=found.optJSONObject(i);names[i]=item==null?"未命名":item.optString("vod_name",item.optString("name","未命名"));}
      if(names.length==0){showInfo("没有搜索结果","接口已连接，但没有返回影视条目。");return;}
      new AlertDialog.Builder(this).setTitle(site.optString("name","影视列表")).setItems(names,(dialog,which)->{
        JSONObject item=found.optJSONObject(which);if(item!=null)loadCmsDetail(site,item);
      }).setNegativeButton("关闭",null).show();
    });
  }
  private interface CmsResult{void onResult(JSONObject data);}
  private String fetchHttpsText(String address,int maxChars) throws Exception {
    if(!isHttpUrl(address))throw new Exception("仅允许 HTTPS 地址");
    OkHttpClient client=ProxySettings.createClient(this);
    Request request=new Request.Builder().url(address).header("Accept","application/json, application/xml, audio/x-mpegurl, */*")
      .header("User-Agent","MantingDrama/2.6").get().build();
    try(Response response=client.newCall(request).execute()){
      if(!response.isSuccessful())throw new Exception("HTTP "+response.code());
      if(response.body()==null)throw new Exception("服务器没有返回内容");
      StringBuilder out=new StringBuilder();
      try(BufferedReader reader=new BufferedReader(new InputStreamReader(response.body().byteStream(),"UTF-8"))){
        String line;while((line=reader.readLine())!=null){out.append(line).append('\n');if(out.length()>maxChars)throw new Exception("返回内容超过安全大小限制");}
      }
      return out.toString();
    }
  }
  private void fetchCmsJson(String address,CmsResult callback){
    if(!isHttpUrl(address)){showInfo("地址无效","仅允许 HTTPS API。");return;}
    new Thread(()->{try{
      JSONObject json=new JSONObject(fetchHttpsText(address,2500000));
      main.post(()->callback.onResult(json));
    }catch(Exception e){main.post(()->showInfo("影视接口请求失败",e.getMessage()==null?"返回内容无法识别":e.getMessage()));}}).start();
  }
  private void loadCmsDetail(JSONObject site,JSONObject item){
    String api=site.optString("api","");
    String id=item.optString("vod_id",item.optString("id",""));
    if(id.isEmpty()){showInfo("无法读取详情","站点没有提供标准 vod_id。");return;}
    fetchCmsJson(cmsEndpoint(api,"ac=detail&ids="+Uri.encode(id)),data->{
      JSONArray rows=data.optJSONArray("list");
      if(rows==null&&data.optJSONObject("data")!=null)rows=data.optJSONObject("data").optJSONArray("list");
      JSONObject detail=rows!=null&&rows.length()>0?rows.optJSONObject(0):null;
      if(detail==null){showInfo("详情不可用","站点没有返回标准详情数据。");return;}
      String title=detail.optString("vod_name",item.optString("vod_name","影视内容"));
      String play=detail.optString("vod_play_url","");
      if(play.isEmpty()){showInfo("暂无播放地址","该条目可能需要登录、会员或专有播放器，暂不能播放。");return;}
      java.util.LinkedHashMap<String,java.util.ArrayList<String>> episodeRoutes=new java.util.LinkedHashMap<>();
      String[] sources=play.split("\\$\\$\\$");
      for(String source:sources){
        String[] eps=source.split("#");
        for(String ep:eps){
          int split=ep.indexOf("$");if(split<0)continue;
          String episode=ep.substring(0,split).trim();
          String url=ep.substring(split+1).trim();
          if(!isHttpUrl(url))continue;
          if(episode.isEmpty())episode="第"+(episodeRoutes.size()+1)+"集";
          java.util.ArrayList<String> routes=episodeRoutes.get(episode);
          if(routes==null){routes=new java.util.ArrayList<>();episodeRoutes.put(episode,routes);}
          if(!routes.contains(url))routes.add(url);
        }
      }
      if(episodeRoutes.isEmpty()){showInfo("没有可用选集","没有解析到 HTTPS 播放地址。不会自动打开不安全的 HTTP 链接。");return;}
      String[] episodes=episodeRoutes.keySet().toArray(new String[0]);
      new AlertDialog.Builder(this).setTitle(title+" · 选择剧集").setItems(episodes,(dialog,which)->{
        String episode=episodes[which];
        chooseEpisodeRoutes(title,episode,episodeRoutes.get(episode));
      }).setNegativeButton("取消",null).show();
    });
  }

  private void chooseEpisodeRoutes(String title,String episode,java.util.ArrayList<String> routes){
    if(routes==null||routes.isEmpty()){showInfo("暂无线路","该集没有可用的 HTTPS 线路。");return;}
    String[] labels=new String[routes.size()];
    for(int i=0;i<routes.size();i++)labels[i]="线路 "+(i+1)+(i==0?"（首选）":"（备用）");
    new AlertDialog.Builder(this).setTitle(episode+" · 选择线路")
      .setMessage("请确认该站点拥有该影视内容的合法播放授权，且允许你所在地区观看。")
      .setItems(labels,(dialog,which)->{
        java.util.ArrayList<String> ordered=new java.util.ArrayList<>();
        ordered.add(routes.get(which));
        for(int i=0;i<routes.size();i++)if(i!=which)ordered.add(routes.get(i));
        new AlertDialog.Builder(this).setTitle("播放确认")
          .setMessage("仅在你确认来源免费、合法且允许当前地区观看时继续。播放失败时会自动尝试已列出的备用线路。")
          .setNegativeButton("取消",null)
          .setPositiveButton("确认播放",(d,w)->{
            Intent intent=new Intent(this,PlayerActivity.class);
            intent.putStringArrayListExtra(PlayerActivity.EXTRA_ROUTES,ordered);
            intent.putExtra(PlayerActivity.EXTRA_TITLE,title+" · "+episode);
            startActivity(intent);
          }).show();
      }).setNegativeButton("取消",null).show();
  }

  private long parseXmltvTime(String value){
    if(value==null)return 0L;
    java.util.regex.Matcher match=java.util.regex.Pattern.compile("^(\\d{12}|\\d{14})(?:\\s*([+-]\\d{4}|Z))?$").matcher(value.trim());
    if(!match.matches())return 0L;
    String digits=match.group(1),zone=match.group(2);
    String pattern=digits.length()==14?"yyyyMMddHHmmss":"yyyyMMddHHmm";
    try{
      java.text.SimpleDateFormat format;
      if("Z".equalsIgnoreCase(zone)){
        format=new java.text.SimpleDateFormat(pattern+" 'Z'",java.util.Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        return format.parse(digits+" Z").getTime();
      }
      if(zone!=null){
        format=new java.text.SimpleDateFormat(pattern+" Z",java.util.Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        return format.parse(digits+" "+zone).getTime();
      }
      format=new java.text.SimpleDateFormat(pattern,java.util.Locale.US);
      format.setTimeZone(java.util.TimeZone.getDefault());
      format.setLenient(false);
      return format.parse(digits).getTime();
    }catch(Exception ignored){return 0L;}
  }
  private String xmlAttribute(String attrs,String key){
    java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:^|\\s)"+java.util.regex.Pattern.quote(key)+"\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(attrs==null?"":attrs);
    if(!m.find())return "";
    String value=m.group(1)!=null?m.group(1):m.group(2);
    return value==null?"":value.trim();
  }
  private String cleanXmlText(String value){
    if(value==null)return "";
    return value.replaceAll("<[^>]+>","").replace("&amp;","&").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&apos;","'").trim();
  }
  private String formatEpgRange(JSONObject program){
    long start=program.optLong("startMs",0L),stop=program.optLong("stopMs",0L);
    if(start<=0L||stop<=start)return "时间未提供";
    java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault());
    return f.format(new java.util.Date(start))+"–"+f.format(new java.util.Date(stop));
  }
  private String findProgramForChannel(JSONObject channel){
    String id=channel.optString("tvgId","").trim(),name=channel.optString("name","").trim();
    long now=System.currentTimeMillis(),nextStart=Long.MAX_VALUE;
    JSONObject current=null,next=null;
    for(int i=0;i<importedPrograms.length();i++){
      JSONObject p=importedPrograms.optJSONObject(i);if(p==null)continue;
      String ch=p.optString("channel","").trim();
      if(!((!id.isEmpty()&&id.equalsIgnoreCase(ch))||(!name.isEmpty()&&name.equalsIgnoreCase(ch))))continue;
      long start=p.optLong("startMs",0L),stop=p.optLong("stopMs",0L);
      if(start<=0L||stop<=start)continue;
      if(start<=now&&now<stop)current=p;
      else if(start>now&&start<nextStart){next=p;nextStart=start;}
    }
    if(current!=null){
      String result="正在播出："+current.optString("title","");
      if(next!=null)result+="  ·  接下来："+next.optString("title","")+"（"+formatEpgRange(next)+"）";
      return result;
    }
    return next==null?"":"接下来："+next.optString("title","")+"（"+formatEpgRange(next)+"）";
  }
  private void addSourceHeader(String title,int count){TextView h=label(title+"  ("+count+")",14,true,fg);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(34));p.topMargin=dp(8);sourceResultList.addView(h,p);}
  private void showSourceManagerDialog(){
    String[] options={"影视数据源（TVBox JSON）","电视直播源（M3U / TXT）","EPG 电子节目单（XMLTV）","手机扫码局域网控制"};
    String[] keys={"source_vod","source_live","source_epg"};
    new AlertDialog.Builder(this).setTitle("数据源管理")
      .setItems(options,(dialog,which)->{
        if(which==3){showLanControlDialog();return;}
        String[] titles={"影视数据源接口（TVBox JSON）","电视直播源接口（M3U / TXT）","EPG 电子节目单接口（XMLTV）"};
        showSingleSourceDialog(keys[which],titles[which]);
      }).setNegativeButton("取消",null).show();
  }
  private void showSingleSourceDialog(String key,String title){
    android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
    EditText input=new EditText(this);input.setSingleLine(true);input.setText(prefs.getString(key,""));input.setHint("https://…");input.setTextSize(14);
    new AlertDialog.Builder(this).setTitle(title).setMessage("请输入你信任且有权使用的 HTTP/HTTPS 地址。保存后可进行格式和连通性检查。")
      .setView(input).setNegativeButton("取消",null)
      .setNeutralButton("测试",(d,w)->testSource(key,input.getText().toString().trim()))
      .setPositiveButton("保存",(d,w)->{String value=input.getText().toString().trim();if(!value.isEmpty()&&!isHttpUrl(value)){showInfo("地址格式不正确","目前只接受 HTTP/HTTPS 地址。");return;}prefs.edit().putString(key,value).apply();showInfo("已保存","接口地址已保存在本机。可再次点击“编辑 / 测试”检查格式。");}).show();
  }
  private void testSource(String key,String address){
    if(!isHttpUrl(address)){showInfo("地址无效","请填写 HTTP/HTTPS 地址。");return;}
    new Thread(()->{try{
      String body=fetchHttpsText(address,3000000);int code=200;
      int count=0;String kind;JSONArray parsed=new JSONArray();
      if("source_live".equals(key)){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?m)^#EXTINF:([^\\r\\n]*),([^\\r\\n]*)\\r?\\n([^#\\r\\n]+)",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(body);
        while(m.find()){String attrs=m.group(1),title=m.group(2).trim(),stream=m.group(3).trim();if(!isHttpUrl(stream))continue;JSONObject item=new JSONObject();item.put("name",title.isEmpty()?"频道":title);item.put("url",stream);
          String tvgId=xmlAttribute(attrs,"tvg-id");if(!tvgId.isEmpty())item.put("tvgId",tvgId);
          String groupTitle=xmlAttribute(attrs,"group-title");if(!groupTitle.isEmpty())item.put("group",groupTitle);
          parsed.put(item);count++;}
        kind="M3U 频道";
      }else if("source_epg".equals(key)){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("<programme\\b([^>]*)>(.*?)</programme>",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.DOTALL).matcher(body);
        while(m.find()&&count<300){
          String attrs=m.group(1),channel=xmlAttribute(attrs,"channel");
          java.util.regex.Matcher t=java.util.regex.Pattern.compile("<title[^>]*>(.*?)</title>",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.DOTALL).matcher(m.group(2));
          if(channel.isEmpty()||!t.find())continue;
          String title=cleanXmlText(t.group(1));if(title.isEmpty())continue;
          JSONObject item=new JSONObject();item.put("channel",channel);item.put("title",title);
          item.put("startMs",parseXmltvTime(xmlAttribute(attrs,"start")));
          item.put("stopMs",parseXmltvTime(xmlAttribute(attrs,"stop")));
          parsed.put(item);count++;
        }
        kind="XMLTV 节目";
      }else{
        JSONObject json=new JSONObject(body);JSONArray sites=json.optJSONArray("sites");if(sites==null)sites=new JSONArray();
        for(int i=0;i<sites.length();i++){JSONObject site=sites.optJSONObject(i);if(site==null)continue;JSONObject item=new JSONObject();item.put("name",site.optString("name","未命名站点"));item.put("api",site.optString("api",""));item.put("type",site.optString("type",""));parsed.put(item);}
        count=parsed.length();kind="TVBox 站点";
      }
      final JSONArray result=parsed;final int total=count;final String label=kind;
      main.post(()->{getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(key,address).putString(key+"_parsed",result.toString()).apply();
        if("source_live".equals(key))importedChannels=result;else if("source_epg".equals(key))importedPrograms=result;else importedSites=result;
        renderImportedSources();renderLibrary();showInfo("接口测试完成","HTTP "+code+"；识别到 "+total+" 个"+label+"。当前支持标准 MacCMS JSON 站点与 M3U/XMLTV 基础格式；Spider/JAR/JS 专有爬虫仍需独立兼容引擎。");});
    }catch(Exception e){main.post(()->showInfo("接口测试失败","无法连接或格式不符合预期："+e.getMessage()));}}).start();
  }
  private LinearLayout recentRow;
  private void buildRecentSection(LinearLayout body){
    TextView h=label("最近观看",19,true,fg);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(36));hp.topMargin=dp(22);body.addView(h,hp);
    recentRow=new LinearLayout(this);recentRow.setOrientation(LinearLayout.HORIZONTAL);
    HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);scroll.addView(recentRow);body.addView(scroll,new LinearLayout.LayoutParams(-1,dp(82)));renderRecent();
  }
  private void renderRecent(){
    if(recentRow==null)return;recentRow.removeAllViews();java.util.LinkedHashSet<String> ids=storedIds("history");int shown=0;
    java.util.ArrayList<String> reverse=new java.util.ArrayList<>(ids);java.util.Collections.reverse(reverse);
    for(String id:reverse){for(int i=0;i<catalogItems.length();i++){JSONObject item=catalogItems.optJSONObject(i);if(item==null)continue;String itemId=item.optString("id",item.optString("title",""));if(!id.equals(itemId))continue;
      String title=item.optString("title","");TextView chip=label("▶  "+title,13,true,fg);chip.setPadding(dp(16),dp(10),dp(16),dp(10));chip.setBackground(glassShape(0xD9233555,14));chip.setFocusable(true);chip.setClickable(true);chip.setOnClickListener(v->{String url=item.optString("url","");boolean portal="official_portal".equals(item.optString("sourceType",""))||item.optBoolean("portalVerified",false);openCatalogItem(item,title,url,portal);});LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(220),-1);cp.rightMargin=dp(8);recentRow.addView(chip,cp);shown++;break;
    }}
    if(shown==0){TextView empty=label("还没有观看记录，播放过的内容会显示在这里。",12,false,muted);empty.setGravity(Gravity.CENTER);recentRow.addView(empty,new LinearLayout.LayoutParams(-1,dp(64)));}
  }

  private void buildCategorySection(LinearLayout body){
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    String[][] actions = {
      {"◉", "点播影视"}, {"▣", "电视直播"}, {"♫", "音乐"}, {"★", "收藏"}, {"◷", "观看历史"}
    };
    for (String[] action : actions) {
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setGravity(Gravity.CENTER);
      card.setBackground(glassShape(0x553B2A68, 16));
      TextView icon = label(action[0], 28, true, fg);
      icon.setGravity(Gravity.CENTER);
      card.addView(icon, new LinearLayout.LayoutParams(-1, dp(38)));
      TextView title = label(action[1], 15, true, fg);
      title.setGravity(Gravity.CENTER);
      card.addView(title, new LinearLayout.LayoutParams(-1, dp(28)));
      focusStyle(card, false);
      card.setOnClickListener(v -> {
        String target = action[1];
        if ("点播影视".equals(target)) showVodCategoryPicker();
        else if ("电视直播".equals(target)) openCategory("电视直播");
        else if ("音乐".equals(target)) openLocalMedia(false);
        else if ("收藏".equals(target)) openCategory("收藏");
        else openCategory("观看历史");
      });
      LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(78), 1f);
      cp.leftMargin = dp(5); cp.rightMargin = dp(5);
      row.addView(card, cp);
    }
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(84));
    rp.bottomMargin = dp(12);
    body.addView(row, rp);
  }
  private void showVodCategoryPicker(){
    String[] categories = {"港剧","日剧","韩剧","泰剧","国产剧","港台剧","电影","动漫","综艺","纪录片","短剧"};
    new AlertDialog.Builder(this).setTitle("点播影视 · 分类")
      .setItems(categories, (dialog, which) -> openCategory(categories[which]))
      .setNegativeButton("取消", null).show();
  }
  private void rebuildCategories(){
    if(categoryRow==null)return; categoryRow.removeAllViews();
    JSONArray cats= catalogCategories.length()>0?catalogCategories:null;
    if(cats!=null){ for(int i=0;i<cats.length();i++){String name=cats.optString(i);if(name.equals("AV")&&!adultCategoryEnabled)continue;addCategory(name);} }
    else for(String s:defaultCategories)addCategory(s);
  }
  private void addCategory(String item){
    if(item==null||item.trim().isEmpty())return;
    TextView t=label(categoryGlyph(item)+"\n"+item,15,true,fg); t.setGravity(Gravity.CENTER); t.setFocusable(true); t.setClickable(true);
    t.setBackground(shape(categoryColor(item),13)); t.setOnFocusChangeListener((v,f)->{v.setBackground(shape(f?Color.rgb(49,113,191):categoryColor(item),13));v.setScaleX(f?1.04f:1f);v.setScaleY(f?1.04f:1f);});
    t.setOnClickListener(v->selectNav(item)); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(112),dp(76));lp.rightMargin=dp(10);categoryRow.addView(t,lp);
  }
  private String categoryGlyph(String s){if(s.equals("音乐"))return "♪";if(s.contains("港"))return "港";if(s.contains("日"))return "桜";if(s.contains("韩"))return "한";if(s.contains("泰"))return "ไทย";if(s.contains("国"))return "中";if(s.equals("电影"))return "◉";if(s.equals("动漫"))return "✦";if(s.equals("综艺"))return "★";return "短";}
  private int categoryColor(String s){if(s.equals("音乐"))return Color.rgb(67,105,155);if(s.contains("港"))return Color.rgb(29,91,157);if(s.contains("日"))return Color.rgb(104,66,151);if(s.contains("韩"))return Color.rgb(151,53,91);if(s.contains("泰"))return Color.rgb(39,118,91);if(s.contains("国"))return Color.rgb(154,91,39);if(s.equals("电影"))return Color.rgb(37,86,141);if(s.equals("动漫"))return Color.rgb(55,79,155);return Color.rgb(36,115,122);}


  // Optional ad placement; disabled by default and remotely configurable.
  private void buildAdSlot(LinearLayout body){
    adSlotView=new LinearLayout(this);adSlotView.setOrientation(LinearLayout.VERTICAL);
    adSlotView.setPadding(dp(18),dp(12),dp(18),dp(12));adSlotView.setBackground(shape(panel2,14));
    adSlotView.addView(label("广告 · AD",10,true,muted));
    adTitleView=label("广告位",16,true,fg);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,dp(30));tp.topMargin=dp(4);adSlotView.addView(adTitleView,tp);
    adBodyView=label("此位置可由管理员配置广告内容。",12,false,muted);adSlotView.addView(adBodyView);
    LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(86));ap.bottomMargin=dp(16);body.addView(adSlotView,ap);
    adSlotView.setVisibility(View.GONE);
  }
  private void renderAdConfig(){
    // The product is permanently ad-free. Ignore remote ad configuration, including popup modes.
    if(adSlotView!=null)adSlotView.setVisibility(View.GONE);
  }

  private void buildTrendingSection(LinearLayout body){
    TextView h=label("热门推荐",19,true,fg);
    LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(34));hp.bottomMargin=dp(8);body.addView(h,hp);
    HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);
    hotRow=new LinearLayout(this);hotRow.setOrientation(LinearLayout.HORIZONTAL);hs.addView(hotRow);
    LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(150));rp.bottomMargin=dp(16);body.addView(hs,rp);
    renderTrending();
  }
  private void renderTrending(){
    if(hotRow==null)return;hotRow.removeAllViews();
    java.util.ArrayList<JSONObject> rows=new java.util.ArrayList<>();
    for(int i=0;i<hotRecommendations.length();i++){JSONObject o=hotRecommendations.optJSONObject(i);if(o!=null)rows.add(o);}
    if(rows.isEmpty()){
      for(int i=0;i<catalogItems.length();i++){
        JSONObject item=catalogItems.optJSONObject(i);
        if(item==null)continue;
        boolean verified=item.optBoolean("freeVerified",false)&&item.optBoolean("licenseVerified",false)&&item.optBoolean("playableVerified",false);
        if(verified&&isHttpUrl(item.optString("url","")))rows.add(item);
      }
    }
    java.util.Collections.sort(rows,(a,b)->Double.compare(trendScore(b),trendScore(a)));
    int target=Math.max(3,Math.min(10,getSharedPreferences(PREFS,MODE_PRIVATE).getInt("hot_recommendation_count",3)));
    int shown=0;
    for(JSONObject o:rows){
      if(shown>=target)break;
      String title=o.optString("title",o.optString("vod_name","")).trim();if(title.isEmpty())continue;
      String score=o.optBoolean("scoreVerified",false)&&o.has("doubanScore")?"豆瓣 "+o.optString("doubanScore"):"评分待核验";
      String heat=o.optString("heatLabel","近期热度上升");
      LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(7),dp(6),dp(7),dp(5));card.setBackground(glassSurface(12));
      ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setBackground(shape(WALL_COLORS[0][1],9));
      int posterHeight = Math.max(dp(180), Math.round(getResources().getDisplayMetrics().heightPixels * 0.295f));
       card.addView(poster,new LinearLayout.LayoutParams(-1,posterHeight));
      String image=o.optString("imageUrl",o.optString("vod_pic",""));if(image.startsWith("https://"))loadPosterImage(image,poster);
      TextView name=label(title,16,true,fg);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(20));np.topMargin=dp(3);card.addView(name,np);
      TextView meta=label(score+" · "+heat,12,true,Color.rgb(255,211,137));meta.setSingleLine(true);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(meta);
      String url=o.optString("url",o.optString("vod_url",""));if(isHttpUrl(url)){card.setFocusable(true);card.setClickable(true);card.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){showInfo("无法打开","官方播放入口暂时无法打开。");}});}
       int posterWidth = Math.max(dp(116), Math.round(posterHeight * 0.64f));
       LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(posterWidth,-1);cp.rightMargin=dp(10);hotRow.addView(card,cp);shown++;
    }
    if(shown==0){
      TextView empty=label("暂无已核验的热门内容",15,false,muted);
      empty.setGravity(Gravity.CENTER);
      hotRow.addView(empty,new LinearLayout.LayoutParams(dp(240),dp(130)));
    }
  }
  private void loadPosterImage(String imageUrl,ImageView target){
    Thread worker=new Thread(()->{
      try{
        Request request=new Request.Builder().url(imageUrl).header("User-Agent","MantingDrama/2.7").get().build();
        byte[] bytes;
        try(Response response=ProxySettings.createClient(this).newCall(request).execute()){
          if(!response.isSuccessful()||response.body()==null||response.body().contentLength()>1500000)return;
          java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
          try(java.io.InputStream in=response.body().byteStream()){
            byte[] buffer=new byte[8192];int count;while((count=in.read(buffer))!=-1){if(out.size()+count>1500000)return;out.write(buffer,0,count);}
          }
          bytes=out.toByteArray();
        }
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        int sample=1;while(bounds.outWidth/sample>600||bounds.outHeight/sample>400)sample*=2;
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(bitmap!=null)main.post(()->target.setImageBitmap(bitmap));
      }catch(Exception ignored){}
    });worker.setDaemon(true);worker.start();
  }
  private double trendScore(JSONObject o){
    double rating=o.optBoolean("scoreVerified",false)?o.optDouble("doubanScore",0):0;
    double votes=o.optBoolean("scoreVerified",false)?o.optDouble("scoreCount",0):0;
    double heat=o.optDouble("heatScore",0);
    double freshness=o.optDouble("freshnessScore",0);
    double confidence=Math.min(1.0,Math.log10(Math.max(1,votes)+1)/4.0);
    return rating*10.0*confidence + heat*0.35 + freshness*0.15;
  }
  private void buildOwnerPanel(LinearLayout body){
    ownerPanelCard = new LinearLayout(this);
    ownerPanelCard.setOrientation(LinearLayout.HORIZONTAL);
    ownerPanelCard.setGravity(Gravity.CENTER_VERTICAL);
    ownerPanelCard.setPadding(dp(14),dp(12),dp(14),dp(12));
    ownerPanelCard.setBackground(glassShape(0x553B2A68,16));
    featuredImageView=new ImageView(this);
    featuredImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
    featuredImageView.setBackground(shape(panel2,12));
    featuredImageView.setClipToOutline(true);
    ownerPanelCard.addView(featuredImageView,new LinearLayout.LayoutParams(dp(220),dp(142)));
    LinearLayout copy=new LinearLayout(this);
    copy.setOrientation(LinearLayout.VERTICAL);
    copy.setPadding(dp(16),0,dp(8),0);
    featuredTitleView=label("",17,true,fg);copy.addView(featuredTitleView);
    featuredBodyView=label("",13,false,muted);
    featuredBodyView.setPadding(0,dp(8),0,0);copy.addView(featuredBodyView);
    ownerPanelCard.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(166));
    cp.bottomMargin=dp(20);body.addView(ownerPanelCard,cp);
    renderOwnerPanel();
  }
  private void renderOwnerPanel(){
    if(featuredTitleView==null||ownerPanelCard==null)return;
    String title=featuredPanel.optString("title","").trim();
    String body=featuredPanel.optString("body","").trim();
    String image=featuredPanel.optString("imageUrl","").trim();
    boolean configured=!title.isEmpty()||!body.isEmpty()||image.startsWith("https://");
    ownerPanelCard.setVisibility(configured?View.VISIBLE:View.GONE);
    if(!configured)return;
    featuredTitleView.setText(title);
    featuredBodyView.setText(body);
    featuredImageView.setImageDrawable(shape(panel2,12));
    if(image.startsWith("https://"))loadFeaturedImage(image);
  }
  private void loadFeaturedImage(String imageUrl){
    Thread t=new Thread(()->{
      try{
        Request request=new Request.Builder().url(imageUrl).header("User-Agent","MantingDrama/2.7").get().build();
        byte[] bytes;
        try(Response response=ProxySettings.createClient(this).newCall(request).execute()){
          if(!response.isSuccessful()||response.body()==null)throw new Exception("图片请求失败");
          if(response.body().contentLength()>3*1024*1024)throw new Exception("图片超过3MB安全限制");
          java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
          try(java.io.InputStream in=response.body().byteStream()){
            byte[] buffer=new byte[8192];int count;
            while((count=in.read(buffer))!=-1){if(out.size()+count>3*1024*1024)throw new Exception("图片超过3MB安全限制");out.write(buffer,0,count);}
          }
          bytes=out.toByteArray();
        }
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        int sample=1;while(bounds.outWidth/sample>900||bounds.outHeight/sample>700)sample*=2;
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;
        Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(bitmap!=null)main.post(()->{if(featuredImageView!=null)featuredImageView.setImageBitmap(bitmap);});
      }catch(Exception ignored){}
    });
    t.setDaemon(true);t.start();
  }

  private void buildLibrarySection(LinearLayout body){
    LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
    libraryHeading=label(librarySectionTitle(),19,true,fg);
    row.addView(libraryHeading,new LinearLayout.LayoutParams(0,dp(36),1));
    row.addView(label("仅展示核验通过的免费授权资源",12,false,muted));body.addView(row);
    libraryList=new LinearLayout(this);libraryList.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);body.addView(libraryList,lp);
    renderLibrary();
  }

  private void renderLiveChannels(String query){
    if(libraryList==null)return;
    libraryList.removeAllViews();
    int shown=0;
    for(int i=0;i<importedChannels.length();i++){
      JSONObject channel=importedChannels.optJSONObject(i);
      if(channel==null)continue;
      String name=channel.optString("name","频道");
      String group=channel.optString("group","未分组");
      String hay=(name+" "+group).toLowerCase();
      if(!query.isEmpty()&&!hay.contains(query))continue;
      if("CCTV中央台".equals(currentCategory)&&!(hay.contains("cctv")||hay.contains("央视")||hay.contains("中央")))continue;
      if("香港地方台".equals(currentCategory)&&!(hay.contains("香港")||hay.contains("tvb")||hay.contains("hk")))continue;
      if("地方台".equals(currentCategory)&&(hay.contains("香港")||hay.contains("tvb")||hay.contains("cctv")||hay.contains("央视")||hay.contains("中央")))continue;
      String url=channel.optString("url","");
      LinearLayout card=new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setPadding(dp(14),dp(10),dp(14),dp(10));
      card.setBackground(glassShape(0x77362B60,14));
      card.setFocusable(true);card.setClickable(true);
      card.addView(label("▶  "+name,16,true,fg));
      card.addView(label(group+" · "+(findProgramForChannel(channel).isEmpty()?"节目单未知":findProgramForChannel(channel)),11,false,muted));
      card.setOnFocusChangeListener((v,focused)->{
        v.setBackground(focusDrawable(false,focused));
        if(focused)v.playSoundEffect(android.view.SoundEffectConstants.CLICK);
      });
      card.setOnClickListener(v->{
        if(!url.startsWith("https://")&&!url.startsWith("http://")){showInfo("频道地址无效","此频道没有可用的 HTTP/HTTPS 播放地址。");return;}
        new AlertDialog.Builder(this).setTitle("播放前确认")
          .setMessage("请确认该频道来源具有合法播放授权，且允许在当前地区观看。")
          .setNegativeButton("取消",null)
          .setPositiveButton("播放",(d,w)->{
            Intent play=new Intent(this,PlayerActivity.class);
            play.putExtra(PlayerActivity.EXTRA_URL,url);
            play.putExtra(PlayerActivity.EXTRA_TITLE,name);
            startActivity(play);
          }).show();
      });
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
      lp.bottomMargin=dp(8);
      libraryList.addView(card,lp);
      shown++;
    }
    if(shown==0){
      TextView empty=label(importedChannels.length()==0?"尚未导入直播源。请进入「数据源」添加 M3U 频道列表。":"当前分类没有匹配的频道。",14,false,muted);
      empty.setGravity(Gravity.CENTER);
      libraryList.addView(empty,new LinearLayout.LayoutParams(-1,dp(130)));
    }
  }

  private void renderLibrary(){
    if(libraryList==null)return; libraryList.removeAllViews();
    String query=search==null?"":search.getText().toString().trim().toLowerCase();
    if ("电视直播".equals(currentCategory) || "CCTV中央台".equals(currentCategory) || "香港地方台".equals(currentCategory) || "地方台".equals(currentCategory)) {
      renderLiveChannels(query);
      return;
    }
    int shown=0;
    for(int i=0;i<catalogItems.length();i++){
      JSONObject item=catalogItems.optJSONObject(i); if(item==null)continue;
      boolean portal="official_portal".equals(item.optString("sourceType","")) || item.optBoolean("portalVerified",false);
      String title=item.optString("title","");String category=item.optString("category","");
      String hay=(title+" "+category+" "+item.optString("description","")).toLowerCase();
      if(hay.matches("(?s).*(购物|电视购物|直播带货|带货|商城|秒杀|团购|促销|优惠券|商品推荐|购物频道).*"))continue;
      if(!portal && (!item.optBoolean("freeVerified",false)||!item.optBoolean("licenseVerified",false)||!item.optBoolean("playableVerified",false)))continue;
      String url=item.optString("url",""); if(!isHttpUrl(url))continue;
      if(currentCategory.equals("首页")&&portal)continue;
      // The live-TV shelf must contain verified live streams only, never generic portal links.
      if(currentCategory.equals("电视直播") && (portal || !item.optBoolean("live",false)))continue;
      if(currentCategory.equals("收藏") && !isSaved(item.optString("id",title)))continue;
      if(currentCategory.equals("观看记录") && !hasHistory(item.optString("id",title)))continue;
      if(!currentCategory.equals("首页")&&!currentCategory.equals("电视直播")&&!currentCategory.equals("收藏")&&!currentCategory.equals("观看记录")&&!currentCategory.equals("设置")&&!category.equals(currentCategory))continue;
      if(!query.isEmpty()&&!hay.contains(query))continue;
      LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(16),dp(12),dp(16),dp(12));card.setBackground(glassSurface(14));card.setFocusable(true);card.setClickable(true);
      TextView name=label(title,17,true,fg);card.addView(name);String kind=portal?"官方平台入口（非直播放流）":"已核验播放资源";
      TextView desc=label(kind+"  ·  "+item.optString("description","官方播放入口"),12,false,muted);card.addView(desc);
      card.setOnFocusChangeListener((v,f)->v.setBackground(f?focusDrawable(false,true):glassSurface(14)));
      card.setOnClickListener(v->openCatalogItem(item,title,url,portal));
      LinearLayout actions=new LinearLayout(this);actions.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
      TextView favorite=label(isSaved(item.optString("id",title))?"★ 已收藏":"☆ 收藏",12,true,Color.rgb(255,211,137));favorite.setGravity(Gravity.CENTER);favorite.setPadding(dp(14),dp(7),dp(14),dp(7));favorite.setFocusable(true);favorite.setClickable(true);favorite.setOnClickListener(v->{toggleFavorite(item.optString("id",title));renderLibrary();});
      actions.addView(favorite);card.addView(actions);
      LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(8);libraryList.addView(card,cp);shown++;
    }
    if(shown==0){
      LinearLayout empty=new LinearLayout(this);empty.setOrientation(LinearLayout.VERTICAL);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(22),dp(18),dp(22));empty.setBackground(glassSurface(16));
      TextView icon=label("☾",34,true,Color.rgb(255,224,165));icon.setGravity(Gravity.CENTER);empty.addView(icon,new LinearLayout.LayoutParams(-1,dp(48)));
      String emptyTitle,emptyMessage;
      if(!query.isEmpty()){emptyTitle="没有找到匹配内容";emptyMessage="试试其他剧名或关键词。";}
      else if(currentCategory.equals("收藏")){emptyTitle="暂无收藏";emptyMessage="在影视条目上选择“收藏”，喜欢的内容就会保存在本机。";}
      else if(currentCategory.equals("观看记录")){emptyTitle="暂无观看记录";emptyMessage="打开官方入口或已核验播放资源后，这里会显示你的观看记录。";}
      else if(currentCategory.equals("音乐")){emptyTitle="暂无已核验的免费音乐";emptyMessage="只收录无需付费、具有合法播放授权且线路稳定的音乐；未核验的歌曲不会展示。";}
      else{emptyTitle="云端片库等待核验内容";emptyMessage="不会用未经授权或无法播放的链接充数。片库内容可通过云端增加，无需重新安装应用。";}
      statusTitle=label(emptyTitle,18,true,fg);statusTitle.setGravity(Gravity.CENTER);empty.addView(statusTitle);
      statusBody=label(emptyMessage,13,false,muted);statusBody.setGravity(Gravity.CENTER);statusBody.setPadding(0,dp(8),0,0);empty.addView(statusBody);
      libraryList.addView(empty,new LinearLayout.LayoutParams(-1,dp(170)));
    }
  }

  private java.util.LinkedHashSet<String> storedIds(String key){
    java.util.LinkedHashSet<String> ids=new java.util.LinkedHashSet<>();
    try{JSONArray a=new JSONArray(getSharedPreferences(PREFS,MODE_PRIVATE).getString(key,"[]"));for(int i=0;i<a.length();i++){String id=a.optString(i,"");if(!id.isEmpty())ids.add(id);}}catch(Exception ignored){}
    return ids;
  }
  private boolean isSaved(String id){return storedIds("favorites").contains(id);}
  private boolean hasHistory(String id){return storedIds("history").contains(id);}
  private void toggleFavorite(String id){
    java.util.LinkedHashSet<String> ids=storedIds("favorites");if(ids.contains(id))ids.remove(id);else ids.add(id);
    getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("favorites",new JSONArray(ids).toString()).apply();
  }
  private void recordHistory(String id){
    java.util.LinkedHashSet<String> ids=storedIds("history");ids.remove(id);ids.add(id);
    while(ids.size()>100)ids.remove(ids.iterator().next());
    getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString("history",new JSONArray(ids).toString()).apply();
    renderRecent();
  }
  private void openCatalogItem(JSONObject item,String title,String url,boolean portal){
    String id=item.optString("id",title);recordHistory(id);
    try{
      if(portal){
        Intent open=new Intent(this,PortalActivity.class);
        open.putExtra(PortalActivity.EXTRA_URL,url);
        open.putExtra(PortalActivity.EXTRA_TITLE,title);
        startActivity(open);
        return;
      }
      if(!portal){
        java.util.ArrayList<String> safeRoutes=new java.util.ArrayList<>();
        JSONArray routes=item.optJSONArray("playbackRoutes");
        if(routes!=null && routes.length()>0){
          for(int i=0;i<routes.length();i++){
            JSONObject route=routes.optJSONObject(i);if(route==null)continue;
            String routeUrl=route.optString("url","");
            boolean verified=route.optBoolean("freeVerified",false)&&route.optBoolean("licenseVerified",false)&&route.optBoolean("playableVerified",false);
            if(verified&&isHttpUrl(routeUrl)&&!safeRoutes.contains(routeUrl))safeRoutes.add(routeUrl);
          }
        }else if(item.optBoolean("freeVerified",false)&&item.optBoolean("licenseVerified",false)&&item.optBoolean("playableVerified",false)&&isHttpUrl(url)){
          safeRoutes.add(url);
        }
        if(!safeRoutes.isEmpty()){
          Intent play=new Intent(this,PlayerActivity.class);
          play.putExtra(PlayerActivity.EXTRA_URL,safeRoutes.get(0));
          play.putStringArrayListExtra(PlayerActivity.EXTRA_ROUTES,safeRoutes);
          play.putExtra(PlayerActivity.EXTRA_TITLE,title);
          startActivity(play);
          return;
        }
      }
      startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
    }catch(Exception e){showInfo("无法打开",portal?"官方播放入口暂时无法打开。":"播放资源暂时无法打开，请稍后重试。");}
  }

  private void selectNav(String item){
    if ("数据源".equals(item)) { showSourceManagerDialog(); return; }
    if ("本地媒体".equals(item) || "音乐".equals(item)) { openLocalMedia(false); return; }
    if ("互联网".equals(item)) { startActivity(new Intent(this, BrowserActivity.class)); return; }
    if ("搜索".equals(item)) { openCategory("搜索"); if (search != null) search.requestFocus(); return; }
    if ("点播影视".equals(item)) { showVodCategoryPicker(); return; }
    if(item.equals("AV")){
      if(!adultCategoryEnabled){showInfo("分类暂未开放","AV 分类默认隐藏，待管理员在云端开启后显示。");return;}
      new AlertDialog.Builder(this).setTitle("成年人内容提示").setMessage("此分类仅供达到所在地法定成年年龄的用户访问。请确认你已达到法定成年年龄，并遵守当地法律及内容平台规则。当前版本仅预留分类入口，尚未配置内容源。")
        .setNegativeButton("取消",null).setPositiveButton("我已成年，继续",(d,w)->openCategory("AV")).show();return;
    }
    openCategory(item);
  }
  private String librarySectionTitle() {
    if ("收藏".equals(currentCategory)) return "我的收藏";
    if ("观看记录".equals(currentCategory)) return "观看记录";
    if ("电视直播".equals(currentCategory) || "CCTV中央台".equals(currentCategory)
        || "香港地方台".equals(currentCategory) || "地方台".equals(currentCategory)) return currentCategory;
    if ("首页".equals(currentCategory)) return "片库";
    return currentCategory;
  }

  private void openCategory(String item){
    currentCategory = "观看历史".equals(item) ? "观看记录" : item;
    if(item.equals("设置")){showSettings();return;}
    boolean home = "首页".equals(currentCategory);
    if (homeContent != null) homeContent.setVisibility(home ? View.VISIBLE : View.GONE);
    if (librarySection != null) librarySection.setVisibility(home ? View.GONE : View.VISIBLE);
    if (libraryHeading != null) libraryHeading.setText(librarySectionTitle());
    if (pageTitleView != null) pageTitleView.setText(librarySectionTitle());
    boolean homePage = "首页".equals(currentCategory);
    if (pageTitleView != null) pageTitleView.setVisibility(homePage ? View.INVISIBLE : View.VISIBLE);
    if (search != null) search.setVisibility(homePage ? View.GONE : View.VISIBLE);
    if (syncLabel != null) syncLabel.setVisibility(homePage ? View.GONE : View.VISIBLE);
    // Favorites and viewing history are backed by local SharedPreferences and are rendered by renderLibrary().
    renderLibrary();
    if(selectedNav!=null)selectedNav.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);
    for(int i=0;i<sideNav.getChildCount();i++){View c=sideNav.getChildAt(i);if(c instanceof ScrollView){LinearLayout l=(LinearLayout)((ScrollView)c).getChildAt(0);for(int j=0;j<l.getChildCount();j++){TextView v=(TextView)l.getChildAt(j);boolean active=v.getText().toString().endsWith(item);v.setBackground(shape(active?Color.rgb(27,91,164):panel2,12));v.setTypeface(Typeface.DEFAULT,active?Typeface.BOLD:Typeface.NORMAL);if(active)selectedNav=v;}}}
  }
  private void startLanControlServer(){
    if(lanControlServer!=null&&lanControlServer.isRunning())return;
    lanControlServer=new LanControlServer();
    boolean started=lanControlServer.start((key,value)->main.post(()->testSource(key,value)));
    if(!started)android.util.Log.i("MantingLAN","No private LAN IPv4 address; retry when the app returns to foreground.");
  }
  private void showLanControlDialog(){
    if(lanControlServer==null||!lanControlServer.isRunning())startLanControlServer();
    if(lanControlServer==null||!lanControlServer.isRunning()){
      showInfo("局域网控制暂不可用","请确认投影仪已连接 Wi-Fi 或网线，然后重新打开此页面。");
      return;
    }
    String url=lanControlServer.getAddress();
    try{
      com.google.zxing.common.BitMatrix matrix=new com.google.zxing.qrcode.QRCodeWriter()
        .encode(url,com.google.zxing.BarcodeFormat.QR_CODE,dp(230),dp(230));
      Bitmap bitmap=Bitmap.createBitmap(matrix.getWidth(),matrix.getHeight(),Bitmap.Config.ARGB_8888);
      for(int x=0;x<matrix.getWidth();x++)for(int y=0;y<matrix.getHeight();y++)
        bitmap.setPixel(x,y,matrix.get(x,y)?Color.BLACK:Color.WHITE);
      LinearLayout content=new LinearLayout(this);
      content.setOrientation(LinearLayout.VERTICAL);
      content.setGravity(Gravity.CENTER);
      content.setPadding(dp(18),dp(12),dp(18),dp(8));
      ImageView qr=new ImageView(this);
      qr.setImageBitmap(bitmap);
      content.addView(qr,new LinearLayout.LayoutParams(dp(230),dp(230)));
      TextView address=label(url,14,true,fg);
      address.setGravity(Gravity.CENTER);
      address.setPadding(0,dp(10),0,dp(8));
      content.addView(address);
      TextView note=label("手机与投影仪连接同一 Wi-Fi 后，用微信扫一扫或浏览器扫码打开。可粘贴影视、直播和 EPG 数据源地址；不提供文件上传。",12,false,muted);
      note.setGravity(Gravity.CENTER);
      content.addView(note);
      new AlertDialog.Builder(this).setTitle("手机局域网控制")
        .setView(content).setNegativeButton("关闭",null)
        .setNeutralButton("复制地址",(d,w)->{
          android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
          cm.setPrimaryClip(android.content.ClipData.newPlainText("曼婷局域网控制地址",url));
          Toast.makeText(this,"地址已复制",Toast.LENGTH_SHORT).show();
        }).show();
    }catch(Exception e){showInfo("二维码生成失败","无法生成局域网二维码，请稍后重试。");}
  }

  private void showWallpaperScenePicker(){
    String[] scenes={
      "恢复首页默认背景 · 月夜女剑士",
      "樱花月夜","月下女剑士","月光森林","古都宫殿","月夜港湾",
      "新月山峦","湖面月影","月下城市","雪夜月色","竹林月夜",
      "樱花满月","沙漠月夜","灯塔与月海","云雾遮月","古塔月影",
      "花野月色","月下瀑布","月照海岸","月下村落","月食之夜"
    };
    new AlertDialog.Builder(this).setTitle("选择预设壁纸场景")
      .setSingleChoiceItems(scenes,useReferenceWallpaper?0:wallpaperIndex+1,(dialog,which)->{
        if(which==0){
          useReferenceWallpaper=true;
          wallpaperIndex=0;
          getSharedPreferences(PREFS,MODE_PRIVATE).edit()
            .remove(WALL_SCENE_KEY).remove(WALL_KEY).remove("custom_wallpaper_uri").apply();
        }else{
          useReferenceWallpaper=false;
          wallpaperIndex=which-1;
          getSharedPreferences(PREFS,MODE_PRIVATE).edit()
            .putInt(WALL_SCENE_KEY,wallpaperIndex).putInt(WALL_KEY,wallpaperIndex)
            .remove("custom_wallpaper_uri").apply();
        }
        dialog.dismiss();
        buildShell();
        showInfo("壁纸已切换",which==0
          ?"已恢复月夜女剑士首页参考背景。主题与壁纸分别保存。"
          :"已切换为："+scenes[which]+"。该选择会保存在本机，下次启动继续使用。");
      }).setNegativeButton("关闭",null).show();
  }
  private void showSettings(){
    ScrollView scroll=new ScrollView(this);
    LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
    list.setPadding(dp(12),dp(10),dp(12),dp(10));scroll.addView(list);
    addSettingsGlassOption(list,"🎨  主题样式","唯一主题：月光淡紫",()->showInfo("主题样式","当前版本只保留月光淡紫唯一主题，不提供其他配色主题。"));
    addSettingsGlassOption(list,"🌙  预设壁纸场景","20 个离线月夜场景；切换只更改底层背景",()->showWallpaperScenePicker());
    addSettingsGlassOption(list,"✨  毛玻璃外观调节","统一调整各页面选项框的玻璃底色浓度；初始约20%透光",()->showGlassAppearanceDialog());
    addSettingsGlassOption(list,"📺  影视数据源与直播源","管理影视和直播来源",()->showSourceManagerDialog());
    addSettingsGlassOption(list,"🌐  代理设置（本机）","配置本机网络代理",()->{try{startActivity(new Intent(this,ProxySubscriptionActivity.class));}catch(Exception e){showInfo("无法打开","代理订阅设置暂时无法打开。");}});
    addSettingsGlassOption(list,"🎬  首页热门推荐数量","自定义首页推荐卡片数量",()->{
      String[] counts={"3个","4个","5个","6个","8个","10个"};
      new AlertDialog.Builder(this).setTitle("首页热门推荐位数量").setItems(counts,(cd,index)->{
        int[] values={3,4,5,6,8,10};getSharedPreferences(PREFS,MODE_PRIVATE).edit().putInt("hot_recommendation_count",values[index]).apply();
        renderTrending();showInfo("已保存","首页推荐位数量已调整为 "+values[index]+" 个。");
      }).setNegativeButton("取消",null).show();
    });
    addSettingsGlassOption(list,"📱  手机扫码局域网控制","使用同一 Wi-Fi 的手机管理数据源",()->showLanControlDialog());
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle("设置 · "+WALL_NAMES[themeIndex]+"毛玻璃").setView(scroll).setNegativeButton("关闭",null).create();
    dialog.show();
  }
  private void addSettingsGlassOption(LinearLayout parent,String title,String subtitle,Runnable action){
    LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(14),dp(10),dp(14),dp(10));card.setBackground(glassSurface(14));
    TextView heading=label(title,15,true,fg);card.addView(heading);
    TextView detail=label(subtitle,11,false,muted);card.addView(detail);
    card.setFocusable(true);card.setClickable(true);focusStyle(card,false);card.setOnClickListener(v->action.run());
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(62));lp.bottomMargin=dp(8);parent.addView(card,lp);
  }
  private void showGlassAppearanceDialog(){
    LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(16),dp(8),dp(16),dp(8));
    int current=getSharedPreferences(PREFS,MODE_PRIVATE).getInt("glass_alpha_global",204);
    TextView value=label("玻璃底色不透明度："+Math.round(current*100f/255f)+"%（约20%透光）",13,true,fg);
    panel.addView(value);
    SeekBar opacity=new SeekBar(this);opacity.setMax(122);opacity.setProgress(current-120);panel.addView(opacity);
    opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){int a=120+progress;value.setText("玻璃底色不透明度："+Math.round(a*100f/255f)+"%（透光约"+(100-Math.round(a*100f/255f))+"%）");}
      public void onStartTrackingTouch(SeekBar bar){}
      public void onStopTrackingTouch(SeekBar bar){}
    });
    TextView blurValue=label("背景模糊强度："+MantingThemeComponents.glassBlur(this)+"%（独立于透明度）",13,true,fg);
    panel.addView(blurValue);
    SeekBar blur=new SeekBar(this);blur.setMax(100);blur.setProgress(MantingThemeComponents.glassBlur(this));panel.addView(blur);
    blur.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
      public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){blurValue.setText("背景模糊强度："+progress+"%（独立于透明度）");}
      public void onStartTrackingTouch(SeekBar bar){}
      public void onStopTrackingTouch(SeekBar bar){}
    });
    new AlertDialog.Builder(this).setTitle("毛玻璃外观").setView(panel)
      .setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->{
        getSharedPreferences(PREFS,MODE_PRIVATE).edit()
          .putInt("glass_alpha_global",120+opacity.getProgress())
          .putInt(MantingThemeComponents.KEY_GLASS_BLUR,blur.getProgress()).apply();
        if(rootView!=null)buildShell();
        showInfo("已保存","透明度与模糊强度已分别保存。Android 9 的真实背景模糊能力仍需兼容实现和实机验收。");
      }).show();
  }

  private void showInfo(String title,String message){new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("知道了",(d,w)->d.dismiss()).show();}

  private void refreshCatalog(boolean manual){
    if(syncLabel!=null)syncLabel.setText("  …  正在更新  ");
    Thread worker=new Thread(()->{
      try{
        String json=fetchHttpsText(CATALOG_URL,5*1024*1024);
        JSONObject test=new JSONObject(json);getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(CACHE_KEY,json).apply();
        main.post(()->{parseCatalog(json,true);if(syncLabel!=null)syncLabel.setText("  ✓  已更新  ");if(manual)showInfo("片库更新完成","已获取云端目录。新增经过核验的内容后，会在这里自动显示，无需重新安装。");});
      }catch(Exception e){main.post(()->{if(syncLabel!=null)syncLabel.setText("  ↻  更新片库  ");if(manual)showInfo("暂时无法连接","云端目录暂时无法访问。应用会继续使用上次缓存的目录；请稍后再试。");});}
    });worker.setDaemon(true);worker.start();
  }

  // Searches, playback events and device identifiers remain on-device.

  private void parseCatalog(String raw,boolean refreshUi){
    try{JSONObject root=new JSONObject(raw);JSONArray items=root.optJSONArray("items");JSONArray cats=root.optJSONArray("categories");
      catalogItems=items==null?new JSONArray():items;catalogCategories=cats==null?new JSONArray():cats;
      hotRecommendations=root.optJSONArray("hotRecommendations")==null?new JSONArray():root.optJSONArray("hotRecommendations");
      featuredPanel=root.optJSONObject("featuredPanel")==null?new JSONObject():root.optJSONObject("featuredPanel");
      adConfig=root.optJSONObject("advertising")==null?new JSONObject():root.optJSONObject("advertising");
      adultCategoryEnabled=root.optBoolean("adultCategoryEnabled",false);
      if(refreshUi){rebuildNavigation();rebuildCategories();renderTrending();renderAdConfig();renderOwnerPanel();renderLibrary();}
      renderAdConfig();
    }catch(Exception ignored){}
  }
  @Override public boolean onKeyDown(int keyCode,KeyEvent event){if(keyCode==KeyEvent.KEYCODE_BACK){if(!"首页".equals(currentCategory)){selectNav("首页");return true;}}return super.onKeyDown(keyCode,event);}
}
