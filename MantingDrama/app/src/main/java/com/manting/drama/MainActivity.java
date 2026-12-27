package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.BitmapDrawable;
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
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
  private static final String CATALOG_URL = "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-platform-foundation/MantingDrama/catalog/catalog.json";
  private String cloudApiBase = "";
  private boolean adultCategoryEnabled = false;
  private static final String PREFS = "manting_settings";
  private static final String CACHE_KEY = "catalog_json";
  private static final String WALL_KEY = "wallpaper";
  private static final String CUSTOM_WALL_KEY = "custom_wallpaper_uri";
  private static final int REQUEST_CUSTOM_WALLPAPER = 7314;
  private static String[] WALL_NAMES = {"月夜蓝","星云紫","海湾月光","午夜森林","极光深蓝"};
  private static int[][] WALL_COLORS = {
    {Color.rgb(5,13,29), Color.rgb(17,43,83), Color.rgb(30,42,77)},
    {Color.rgb(18,10,38), Color.rgb(61,35,104), Color.rgb(35,28,78)},
    {Color.rgb(4,24,42), Color.rgb(13,68,91), Color.rgb(22,49,79)},
    {Color.rgb(7,25,25), Color.rgb(20,67,61), Color.rgb(25,48,61)},
    {Color.rgb(5,18,43), Color.rgb(20,58,105), Color.rgb(39,45,100)}
  };
  private LinearLayout sideNav, page, categoryRow, libraryList, rootView, heroView;
  private EditText search;
  private TextView statusTitle, statusBody, selectedNav, syncLabel, pageTitle, libraryHeading, librarySubheading;
  private String currentCategory = "首页";
  private JSONArray catalogItems = new JSONArray();
  private JSONArray catalogCategories = new JSONArray();
  private JSONArray hotRecommendations = new JSONArray();
  private JSONObject featuredPanel = new JSONObject();
  private JSONObject adConfig = new JSONObject();
  private LinearLayout adSlotView;
  private TextView adTitleView, adBodyView;
  private LinearLayout hotRow;
  private ImageView featuredImageView;
  private TextView featuredTitleView, featuredBodyView;
  private final String[] defaultNav = {"首页","电视直播","节目回放","曼婷音乐","官方入口","收藏","观看记录","设置"};
  private final String[] defaultCategories = {"港剧","日剧","韩剧","韩国短剧","日本短剧","泰国短剧","港澳台短剧","大陆短剧","竖屏微短剧","网络迷你剧","泰剧","国产剧","港台剧","电影","动漫","综艺","纪录片"};
  private int wallpaperIndex = 0;
  private final int panel = Color.rgb(13, 27, 50);
  private final int panel2 = Color.rgb(18, 37, 66);
  private final int fg = Color.rgb(244, 247, 255);
  private final int muted = Color.rgb(155, 174, 201);
  private final int accent = Color.rgb(48, 133, 242);
  private final Handler main = new Handler(Looper.getMainLooper());
  private Runnable searchUploadTask;
  private volatile boolean catalogRefreshInFlight = false;
  private static final int LIBRARY_PAGE_SIZE = 40;
  private int libraryVisibleLimit = LIBRARY_PAGE_SIZE;

  private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
  private int bg() { return WALL_COLORS[wallpaperIndex][0]; }
  private GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
  }
  private TextView label(String value, int size, boolean bold, int color) {
    TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
    t.setGravity(Gravity.CENTER_VERTICAL); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
  }
  private void focusStyle(View v, boolean selected) {
    v.setBackground(shape(selected ? Color.rgb(27,91,164) : panel2, 12));
    v.setOnFocusChangeListener((view, focused) -> {
      view.setBackground(shape(focused ? Color.rgb(42,115,202) : (selected ? Color.rgb(27,91,164) : panel2), 12));
      view.setScaleX(focused ? 1.035f : 1f); view.setScaleY(focused ? 1.035f : 1f);
    });
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    MusicOfflineStore.cleanup(this, false);
    loadBundledThemes();
    wallpaperIndex = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(WALL_KEY, 0);
    if (wallpaperIndex < 0 || wallpaperIndex >= WALL_COLORS.length) wallpaperIndex = 0;
    String cached = CatalogCacheStore.load(this);
    boolean loadedBundledSeed = false;
    if (cached.isEmpty()) {
      cached = loadBundledCatalog();
      if (!cached.isEmpty()) {
        CatalogCacheStore.save(this, cached, "", "");
        loadedBundledSeed = true;
      }
    }
    if (!cached.isEmpty()) parseCatalog(cached, false);
    ResourceGovernor.get(this);
    RuntimeModuleManager.activate(this, RuntimeModuleManager.VOD);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    buildShell();
    applyCustomWallpaper();
    if (loadedBundledSeed || !CatalogCacheStore.isFresh(this, 6L*60L*60L*1000L)) refreshCatalog(false);
    reportAnalytics("open", "");
  }

  private void loadBundledThemes() {
    try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(getAssets().open("themes.json"), "UTF-8"))) {
      StringBuilder json = new StringBuilder();
      String line;
      while ((line = reader.readLine()) != null) json.append(line);
      JSONArray themes = new JSONObject(json.toString()).optJSONArray("themes");
      if (themes == null || themes.length() == 0 || themes.length() > 12) return;
      String[] names = new String[themes.length()];
      int[][] colors = new int[themes.length()][3];
      for (int i = 0; i < themes.length(); i++) {
        JSONObject theme = themes.getJSONObject(i);
        JSONArray palette = theme.getJSONArray("colors");
        if (palette.length() != 3) return;
        names[i] = theme.getString("name");
        for (int j = 0; j < 3; j++) colors[i][j] = Color.parseColor(palette.getString(j));
      }
      WALL_NAMES = names;
      WALL_COLORS = colors;
    } catch (Exception ignored) {
      // Keep the compiled-in Moonlight Blue fallback palette if the asset is unavailable.
    }
  }

  private String loadBundledCatalog() {
    StringBuilder json = new StringBuilder();
    try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(getAssets().open("catalog-seed.json"), "UTF-8"))) {
      String line;
      while ((line = reader.readLine()) != null) {
        json.append(line).append('\n');
        if (json.length() > 2 * 1024 * 1024) return "";
      }
      new JSONObject(json.toString());
      return json.toString();
    } catch (Exception ignored) {
      return "";
    }
  }

  private void buildShell() {
    rootView = new LinearLayout(this); rootView.setOrientation(LinearLayout.HORIZONTAL);
    rootView.setBackgroundColor(bg()); rootView.setPadding(dp(18),dp(14),dp(18),dp(14));
    sideNav = new LinearLayout(this); sideNav.setOrientation(LinearLayout.VERTICAL);
    sideNav.setPadding(dp(8),dp(8),dp(8),dp(8)); sideNav.setBackground(shape(panel,18));
    rootView.addView(sideNav,new LinearLayout.LayoutParams(dp(178),-1));
    LinearLayout brand = new LinearLayout(this); brand.setOrientation(LinearLayout.VERTICAL); brand.setGravity(Gravity.CENTER);
    brand.setPadding(dp(8),dp(8),dp(8),dp(18));
    ImageView moon = new ImageView(this); moon.setImageResource(R.drawable.moon_launcher); moon.setScaleType(ImageView.ScaleType.CENTER_CROP);
    moon.setBackground(shape(panel2,18)); moon.setClipToOutline(true);
    LinearLayout.LayoutParams moonLp = new LinearLayout.LayoutParams(dp(62),dp(62)); moonLp.bottomMargin=dp(8); brand.addView(moon,moonLp);
    TextView brandName=label("曼婷专享港剧",18,true,fg); brandName.setGravity(Gravity.CENTER); brand.addView(brandName);
    TextView brandSub=label("亚洲影视 · 月光相伴",10,false,muted); brandSub.setGravity(Gravity.CENTER); brand.addView(brandSub);
    sideNav.addView(brand);
    ScrollView navScroll=new ScrollView(this); LinearLayout navList=new LinearLayout(this); navList.setOrientation(LinearLayout.VERTICAL); navScroll.addView(navList);
    sideNav.addView(navScroll,new LinearLayout.LayoutParams(-1,0,1));
    for(String item:navigationItems()){
      if(item.equals("AV")&&!adultCategoryEnabled)continue;
      if(!isFixedNav(item)&&!hasPlayableCategory(item))continue;
      TextView b=label(navGlyph(item)+"   "+item,15,item.equals(currentCategory),fg); b.setPadding(dp(14),0,dp(8),0);
      b.setFocusable(true); b.setClickable(true); focusStyle(b,item.equals(currentCategory)); b.setOnClickListener(v->selectNav(item));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(44)); lp.bottomMargin=dp(5); navList.addView(b,lp);
      if(item.equals(currentCategory)) selectedNav=b;
    }
    page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(20),dp(4),dp(4),dp(4));
    rootView.addView(page,new LinearLayout.LayoutParams(0,-1,1));
    buildTopBar();
    ScrollView scroll=new ScrollView(this); LinearLayout body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(0,dp(10),0,dp(18)); scroll.addView(body);
    page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    buildHero(body); buildAdSlot(body); buildTrendingSection(body); buildOwnerPanel(body); buildCategorySection(body); buildLibrarySection(body);
    setContentView(rootView); if(selectedNav!=null) selectedNav.requestFocus();
  }
  private void rebuildNavigation(){
    if(sideNav==null)return;
    for(int i=0;i<sideNav.getChildCount();i++)if(sideNav.getChildAt(i) instanceof ScrollView){
      ScrollView sc=(ScrollView)sideNav.getChildAt(i);LinearLayout list=(LinearLayout)sc.getChildAt(0);list.removeAllViews();selectedNav=null;
      for(String item:navigationItems()){if(item.equals("AV")&&!adultCategoryEnabled)continue;if(!isFixedNav(item)&&!hasPlayableCategory(item))continue;if(!isFixedNav(item)&&!hasPlayableCategory(item))continue;
        TextView b=label(navGlyph(item)+"   "+item,15,item.equals(currentCategory),fg);b.setPadding(dp(14),0,dp(8),0);b.setFocusable(true);b.setClickable(true);focusStyle(b,item.equals(currentCategory));b.setOnClickListener(v->selectNav(item));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(44));lp.bottomMargin=dp(5);list.addView(b,lp);if(item.equals(currentCategory))selectedNav=b;
      }
    }
  }
  private String navGlyph(String s){ if(s.equals("曼婷音乐"))return "♫"; if(s.equals("首页"))return "⌂"; if(s.equals("收藏"))return "☆"; if(s.equals("观看记录"))return "◷"; if(s.equals("设置"))return "⚙"; if(s.equals("电影"))return "▶"; if(s.equals("动漫"))return "✦"; return "▣"; }

  private void buildTopBar(){
    LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
    pageTitle=label("曼婷专享港剧",23,true,fg); top.addView(pageTitle,new LinearLayout.LayoutParams(0,dp(52),1));
    TextView assistantButton=label("  ✦ 助手  ",14,true,fg); assistantButton.setGravity(Gravity.CENTER); assistantButton.setFocusable(true); assistantButton.setClickable(true); focusStyle(assistantButton,false); assistantButton.setOnClickListener(v->{try{startActivity(new Intent(this,ChatAssistantActivity.class));}catch(Exception e){showInfo("无法打开","智能助手暂时无法打开。");}}); top.addView(assistantButton,new LinearLayout.LayoutParams(-2,dp(42)));
    search=new EditText(this); search.setSingleLine(true); search.setTextSize(14); search.setTextColor(fg); search.setHintTextColor(muted);
    search.setHint("搜索剧名、演员或关键词"); search.setImeOptions(EditorInfo.IME_ACTION_SEARCH); search.setPadding(dp(14),0,dp(14),0); search.setBackground(shape(panel2,22));
    top.addView(search,new LinearLayout.LayoutParams(dp(250),dp(42)));
    syncLabel=label("  ↻  更新片库  ",14,true,fg); syncLabel.setGravity(Gravity.CENTER); syncLabel.setFocusable(true); syncLabel.setClickable(true);
    focusStyle(syncLabel,false); syncLabel.setOnClickListener(v->refreshCatalog(true));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(42)); lp.leftMargin=dp(10); top.addView(syncLabel,lp); page.addView(top);
    search.addTextChangedListener(new TextWatcher(){ public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){libraryVisibleLimit=LIBRARY_PAGE_SIZE;renderLibrary();if(searchUploadTask!=null)main.removeCallbacks(searchUploadTask);final String term=s.toString().trim();if(term.length()>=2){searchUploadTask=()->reportSearch(term);main.postDelayed(searchUploadTask,1200);}} public void afterTextChanged(Editable e){} });
  }

  private void buildHero(LinearLayout body){
    heroView=new LinearLayout(this); heroView.setOrientation(LinearLayout.HORIZONTAL); heroView.setGravity(Gravity.CENTER_VERTICAL);
    heroView.setPadding(dp(28),dp(18),dp(28),dp(18)); applyHeroWallpaper();
    LinearLayout copy=new LinearLayout(this); copy.setOrientation(LinearLayout.VERTICAL);
    copy.addView(label("MOONLIGHT  ·  ASIAN CINEMA",11,true,Color.rgb(169,199,241)));
    TextView heading=label("好故事，\n在月光下相遇",27,true,fg); heading.setPadding(0,dp(8),0,dp(6)); copy.addView(heading);
    copy.addView(label("港剧 · 日剧 · 韩剧 · 泰剧 · 电影 · 短剧",13,false,muted));
    TextView badge=label("  官方来源 · 免费内容优先  ",12,true,Color.WHITE); badge.setGravity(Gravity.CENTER); badge.setBackground(shape(accent,16));
    LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,dp(30)); bp.topMargin=dp(12); copy.addView(badge,bp);
    heroView.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
    TextView moon=label("🌕",78,true,Color.WHITE); moon.setGravity(Gravity.CENTER); heroView.addView(moon,new LinearLayout.LayoutParams(dp(160),dp(150)));
    LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(190)); hp.bottomMargin=dp(18); body.addView(heroView,hp);
  }
  private void applyHeroWallpaper(){
    GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{WALL_COLORS[wallpaperIndex][1],WALL_COLORS[wallpaperIndex][2],WALL_COLORS[wallpaperIndex][0]});
    g.setCornerRadius(dp(18)); if(heroView!=null)heroView.setBackground(g);
  }
  private void buildCategorySection(LinearLayout body){
    TextView h=label("分类浏览",19,true,fg); LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(34)); hp.bottomMargin=dp(8); body.addView(h,hp);
    HorizontalScrollView hs=new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); categoryRow=new LinearLayout(this); categoryRow.setOrientation(LinearLayout.HORIZONTAL); hs.addView(categoryRow);
    rebuildCategories(); LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(80)); rp.bottomMargin=dp(20); body.addView(hs,rp);
  }
  private void rebuildCategories(){
    if(categoryRow==null)return; categoryRow.removeAllViews();
    JSONArray cats= catalogCategories.length()>0?catalogCategories:null;
    if(cats!=null){ for(int i=0;i<cats.length();i++){String name=cats.optString(i);if(name.equals("AV")&&!adultCategoryEnabled)continue;if(!hasPlayableCategory(name))continue;addCategory(name);} }
    else for(String s:defaultCategories)addCategory(s);
  }
  private void addCategory(String item){
    if(item==null||item.trim().isEmpty())return;
    TextView t=label(categoryGlyph(item)+"\n"+item,15,true,fg); t.setGravity(Gravity.CENTER); t.setFocusable(true); t.setClickable(true);
    t.setBackground(shape(categoryColor(item),13)); t.setOnFocusChangeListener((v,f)->{v.setBackground(shape(f?Color.rgb(49,113,191):categoryColor(item),13));v.setScaleX(f?1.04f:1f);v.setScaleY(f?1.04f:1f);});
    t.setOnClickListener(v->selectNav(item)); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(112),dp(76));lp.rightMargin=dp(10);categoryRow.addView(t,lp);
  }
  private String categoryGlyph(String s){if(s.contains("港"))return "港";if(s.contains("日"))return "桜";if(s.contains("韩"))return "한";if(s.contains("泰"))return "ไทย";if(s.contains("国"))return "中";if(s.equals("电影"))return "◉";if(s.equals("动漫"))return "✦";if(s.equals("综艺"))return "★";return "短";}
  private int categoryColor(String s){if(s.contains("港"))return Color.rgb(29,91,157);if(s.contains("日"))return Color.rgb(104,66,151);if(s.contains("韩"))return Color.rgb(151,53,91);if(s.contains("泰"))return Color.rgb(39,118,91);if(s.contains("国"))return Color.rgb(154,91,39);if(s.equals("电影"))return Color.rgb(37,86,141);if(s.equals("动漫"))return Color.rgb(55,79,155);return Color.rgb(36,115,122);}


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
    // This app is designed to remain free and ad-free; remote ad settings are ignored.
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
    for(int i=0;i<hotRecommendations.length();i++){JSONObject o=hotRecommendations.optJSONObject(i);if(o!=null&&historicalContentAllowed(o))rows.add(o);}
    java.util.Collections.sort(rows,(a,b)->Double.compare(trendScore(b),trendScore(a)));
    for(JSONObject o:rows){
      String title=o.optString("title","").trim();if(title.isEmpty())continue;
      String score=o.optBoolean("scoreVerified",false)&&o.has("doubanScore")?"豆瓣 "+o.optString("doubanScore"):"评分待核验";
      String heat=o.optString("heatLabel","近期热度上升");
      LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(12),dp(14),dp(10));card.setBackground(shape(panel,14));
      TextView name=label(title,16,true,fg);card.addView(name);
      TextView meta=label(score,13,true,Color.rgb(255,211,137));LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,dp(30));mp.topMargin=dp(6);card.addView(meta,mp);
      card.addView(label(heat,11,false,muted));
      String url=o.optString("url","");if(url.startsWith("https://")){card.setFocusable(true);card.setClickable(true);card.setOnClickListener(v->{reportAnalytics("content_open",o.optString("id",title));try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){showInfo("无法打开","官方播放入口暂时无法打开。");}});}
      LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(190),-1);cp.rightMargin=dp(10);hotRow.addView(card,cp);
    }
    if(rows.isEmpty()){
      TextView empty=label("暂无已核验的热门推荐；通过验证的内容会在这里展示。",13,false,muted);
      empty.setGravity(Gravity.CENTER);empty.setBackground(shape(panel,14));hotRow.addView(empty,new LinearLayout.LayoutParams(dp(420),-1));
    }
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
    TextView h=label("公共信息",19,true,fg);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(34));hp.bottomMargin=dp(8);body.addView(h,hp);
    LinearLayout panelCard=new LinearLayout(this);panelCard.setOrientation(LinearLayout.HORIZONTAL);panelCard.setGravity(Gravity.CENTER_VERTICAL);panelCard.setPadding(dp(14),dp(12),dp(14),dp(12));panelCard.setBackground(shape(panel,16));
    featuredImageView=new ImageView(this);featuredImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);featuredImageView.setBackground(shape(panel2,12));featuredImageView.setClipToOutline(true);
    panelCard.addView(featuredImageView,new LinearLayout.LayoutParams(dp(220),dp(142)));
    LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);copy.setPadding(dp(16),0,dp(8),0);
    featuredTitleView=label("专属公共信息",17,true,fg);copy.addView(featuredTitleView);
    featuredBodyView=label("此区域内容由管理员通过云端统一更新。",13,false,muted);featuredBodyView.setPadding(0,dp(8),0,0);copy.addView(featuredBodyView);
    panelCard.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(166));cp.bottomMargin=dp(20);body.addView(panelCard,cp);
    renderOwnerPanel();
  }
  private void renderOwnerPanel(){
    if(featuredTitleView==null)return;
    String title=featuredPanel.optString("title","专属公共信息");
    String body=featuredPanel.optString("body","公告与使用提示将在这里显示。");
    String image=featuredPanel.optString("imageUrl","");
    featuredTitleView.setText(title);featuredBodyView.setText(body);
    featuredImageView.setImageDrawable(shape(panel2,12));
    featuredImageView.setVisibility(image.startsWith("https://")?View.VISIBLE:View.GONE);
    if(image.startsWith("https://"))loadFeaturedImage(image);
  }
  private void loadFeaturedImage(String imageUrl){
    Thread t=new Thread(()->{
      HttpURLConnection c=null;
      try{
        c=(HttpURLConnection)new URL(imageUrl).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);
        c.setRequestProperty("User-Agent","MantingDrama/2.1");
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeStream(c.getInputStream(),null,bounds);c.disconnect();c=null;
        int sample=1;while(bounds.outWidth/sample>900||bounds.outHeight/sample>700)sample*=2;
        c=(HttpURLConnection)new URL(imageUrl).openConnection();c.setConnectTimeout(7000);c.setReadTimeout(7000);
        c.setRequestProperty("User-Agent","MantingDrama/2.1");BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;
        Bitmap bitmap=BitmapFactory.decodeStream(c.getInputStream(),null,opts);
        if(bitmap!=null)main.post(()->{if(featuredImageView!=null)featuredImageView.setImageBitmap(bitmap);});
      }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
    });t.setDaemon(true);t.start();
  }

  private void buildLibrarySection(LinearLayout body){
    LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
    libraryHeading=label("为你精选",19,true,fg);row.addView(libraryHeading,new LinearLayout.LayoutParams(0,dp(36),1));
    librarySubheading=label(" ",12,false,muted);row.addView(librarySubheading);body.addView(row);
    libraryList=new LinearLayout(this);libraryList.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);body.addView(libraryList,lp);
    renderLibrary();
  }

  private int regionOrder(String region){String[] regions={"亚洲","欧洲","北美","南美","非洲","大洋洲"};for(int i=0;i<regions.length;i++)if(regions[i].equals(region))return i;return 99;}

  private String countryShortName(String code){
    if("CN".equals(code))return "中国";
    if("GB".equals(code))return "英国";
    if("US".equals(code))return "美国";
    if("JP".equals(code))return "日本";
    if("KR".equals(code))return "韩国";
    if("HK".equals(code))return "香港";
    if("SG".equals(code))return "新加坡";
    if("FR".equals(code))return "法国";
    if("DE".equals(code))return "德国";
    if("IT".equals(code))return "意大利";
    if("ES".equals(code))return "西班牙";
    if("AU".equals(code))return "澳大利亚";
    if("CA".equals(code))return "加拿大";
    if("BR".equals(code))return "巴西";
    if("IN".equals(code))return "印度";
    return "";
  }

  private String shortChannelName(JSONObject item){
    String explicit=item.optString("displayTitle","").trim();
    if(!explicit.isEmpty())return explicit;
    int number=item.optInt("channelNumber",0);
    String code=item.optString("countryCode","").toUpperCase();
    String group=item.optString("channelGroup","");
    if(number>0 && "live".equals(item.optString("contentType",""))){
      if("CN".equals(code) && "CCTV".equalsIgnoreCase(group))return "CCTV"+number;
      String country=""; 
      if("CN".equals(code))country="中国";
      else if("GB".equals(code))country="英国";
      else if("US".equals(code))country="美国";
      else if("JP".equals(code))country="日本";
      else if("KR".equals(code))country="韩国";
      else if("HK".equals(code))country="香港";
      else if("SG".equals(code))country="新加坡";
      else if("FR".equals(code))country="法国";
      else if("DE".equals(code))country="德国";
      else if("IT".equals(code))country="意大利";
      else if("ES".equals(code))country="西班牙";
      else if("AU".equals(code))country="澳大利亚";
      else if("CA".equals(code))country="加拿大";
      else if("BR".equals(code))country="巴西";
      else if("IN".equals(code))country="印度";
      if(!country.isEmpty())return country+number;
    }
    return item.optString("title","");
  }

  private boolean historicalContentAllowed(JSONObject item){
    if(item==null)return false;
    String text=(item.optString("title","")+" "+item.optString("displayTitle","")+" "+
      item.optString("description","")+" "+item.optString("category","")+" "+
      item.optString("genre","")+" "+item.optString("editorialNote","")).toLowerCase();
    boolean sinoJapaneseWar=text.contains("中日战争")||text.contains("中国抗日战争")||
      text.contains("第二次中日战争")||text.contains("抗日战争")||text.contains("抗战")||text.contains("抗日");
    if(!sinoJapaneseWar)return true;
    String review=item.optString("historicalAccuracyReview","");
    if(!"approved".equals(review))return false;
    String[] reject={"抗战神剧","抗日神剧","抗战雷剧","手撕鬼子","包子雷","裤裆藏雷",
      "煽动中日仇恨","挑起中日战争","歪曲中日战争史实","刻意抹黑中国","刻意抹黑其他国家"};
    for(String term:reject)if(text.contains(term))return false;
    return true;
  }

  private boolean verifiedPlayable(JSONObject item){
    if(item==null||!historicalContentAllowed(item))return false;
    String type=item.optString("sourceType","");
    String url=item.optString("playbackUrl","");
    return item.optBoolean("freeVerified",false)
      && item.optBoolean("licenseVerified",false)
      && item.optBoolean("regionVerified",false)
      && item.optBoolean("regionAllowed",false)
      && item.optBoolean("playableVerified",false)
      && ("direct_stream".equals(type)||"authorized_stream".equals(type))
      && url.startsWith("https://");
  }

  private void renderLibrary(){
    if(libraryList==null)return;
    libraryList.removeAllViews();
    if("官方入口".equals(currentCategory)){renderOfficialPortals();return;}
    String activeModule=RuntimeModuleManager.activeModule();
    String query=search==null?"":search.getText().toString().trim().toLowerCase();
    java.util.ArrayList<JSONObject> rows=new java.util.ArrayList<>();
    for(int i=0;i<catalogItems.length();i++){
      JSONObject item=catalogItems.optJSONObject(i);
      if(!verifiedPlayable(item))continue;
      String title=item.optString("title","");
      String display=shortChannelName(item);
      String category=item.optString("category","");
      String type=item.optString("contentType","");
      if(RuntimeModuleManager.LIVE.equals(activeModule) && !"live".equals(type))continue;
      if(RuntimeModuleManager.VOD.equals(activeModule) && "live".equals(type))continue;
      if(currentCategory.equals("电视直播") && !"live".equals(type))continue;
      if(currentCategory.equals("节目回放") && (!"replay".equals(type)||!item.optBoolean("replayAvailable",false)))continue;
      if(currentCategory.equals("首页") && !"vod".equals(type))continue;
      String itemId=item.optString("id","");
      if(currentCategory.equals("收藏") && !isFavorite(itemId))continue;
      if(currentCategory.equals("观看记录") && !isInRecent(itemId))continue;
      if(!currentCategory.equals("首页")&&!currentCategory.equals("电视直播")
          &&!currentCategory.equals("节目回放")&&!currentCategory.equals("收藏")
          &&!currentCategory.equals("观看记录")&&!currentCategory.equals("设置")
          &&!currentCategory.equals("直播源")&&!category.equals(currentCategory))continue;
      String hay=(title+" "+display+" "+category+" "+item.optString("countryCode","")).toLowerCase();
      if(!query.isEmpty()&&!hay.contains(query))continue;
      rows.add(item);
    }
    java.util.Collections.sort(rows,(x,y)->{
      String[] regions={"亚洲","欧洲","北美","南美","非洲","大洋洲"};
      int rx=regionOrder(x.optString("region","")), ry=regionOrder(y.optString("region",""));
      if(rx!=ry)return Integer.compare(rx,ry);
      int country=x.optString("countryCode","ZZ").compareToIgnoreCase(y.optString("countryCode","ZZ"));
      if(country!=0)return country;
      int nx=x.optInt("channelNumber",Integer.MAX_VALUE), ny=y.optInt("channelNumber",Integer.MAX_VALUE);
      if(nx!=ny)return Integer.compare(nx,ny);
      return shortChannelName(x).compareToIgnoreCase(shortChannelName(y));
    });
    java.util.HashMap<String,Integer> visibleChannelNumbers=new java.util.HashMap<>();
    java.util.ArrayList<String> visibleTitles=new java.util.ArrayList<>();
    for(JSONObject item:rows){
      String title=shortChannelName(item);
      if("live".equals(item.optString("contentType","")) && item.optString("displayTitle","").trim().isEmpty()){
        String code=item.optString("countryCode","").toUpperCase();
        String group=item.optString("channelGroup","");
        String key=item.optString("region","")+"|"+code+"|"+group;
        int visibleNo=visibleChannelNumbers.containsKey(key)?visibleChannelNumbers.get(key)+1:1;
        visibleChannelNumbers.put(key,visibleNo);
        if("CN".equals(code)&&"CCTV".equalsIgnoreCase(group))title="CCTV"+visibleNo;
        else {String country=countryShortName(code);if(!country.isEmpty())title=country+visibleNo;}
      }
      visibleTitles.add(title);
    }
    int shown=0;
    for(int rowIndex=0;rowIndex<rows.size()&&rowIndex<libraryVisibleLimit;rowIndex++){
      JSONObject item=rows.get(rowIndex);
      String title=visibleTitles.get(rowIndex);
      String url=item.optString("playbackUrl","");
      LinearLayout card=new LinearLayout(this);
      card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);
      card.setPadding(dp(18),dp(7),dp(18),dp(7));card.setBackground(shape(panel,10));
      card.setFocusable(true);card.setClickable(true);
      int resumeMs="live".equals(item.optString("contentType",""))?0:getSharedPreferences("manting_playback",MODE_PRIVATE).getInt("position_"+item.optString("id",""),0);
      TextView name=label(resumeMs>5000?title+"   · 继续观看":title,18,true,fg);card.addView(name,new LinearLayout.LayoutParams(0,dp(42),1));
      TextView star=label(isFavorite(item.optString("id",""))?"★":"☆",22,true,Color.rgb(255,211,137));
      star.setGravity(Gravity.CENTER);star.setFocusable(true);star.setClickable(true);star.setPadding(dp(12),0,dp(12),0);
      card.addView(star,new LinearLayout.LayoutParams(dp(54),dp(42)));
      star.setOnClickListener(v->{toggleFavorite(item.optString("id",""));star.setText(isFavorite(item.optString("id",""))?"★":"☆");});
      card.setOnFocusChangeListener((v,f)->v.setBackground(shape(f?Color.rgb(35,67,108):panel,10)));
      card.setOnClickListener(v->{
        reportAnalytics("content_open",item.optString("id",title));
        saveRecent(item.optString("id",title));
        Intent play=new Intent(this,PlaybackActivity.class);
        java.util.ArrayList<String> urls=new java.util.ArrayList<>();
        java.util.ArrayList<String> titles=new java.util.ArrayList<>();
        int selected=0;
        for(int n=0;n<rows.size();n++){
          JSONObject entry=rows.get(n);
          urls.add(entry.optString("playbackUrl",""));
          titles.add(visibleTitles.get(n));
          if(entry==item)selected=n;
        }
        java.util.ArrayList<String> contentIds=new java.util.ArrayList<>();
        java.util.ArrayList<String> contentTypes=new java.util.ArrayList<>();
        java.util.ArrayList<String> backupUrlSets=new java.util.ArrayList<>();
        for(JSONObject entry:rows){
          contentIds.add(entry.optString("id",""));
          contentTypes.add(entry.optString("contentType",""));
          JSONArray backups=entry.optJSONArray("backupPlaybackUrls");
          backupUrlSets.add(backups==null?"[]":backups.toString());
        }
        play.putStringArrayListExtra("backup_url_sets",backupUrlSets);
        play.putStringArrayListExtra("urls",urls);
        play.putStringArrayListExtra("titles",titles);
        play.putStringArrayListExtra("content_ids",contentIds);
        play.putStringArrayListExtra("content_types",contentTypes);
        play.putExtra("index",selected);
        play.putExtra("module",RuntimeModuleManager.activeModule());
        play.putExtra("url",url);play.putExtra("title",title);
        play.putExtra("content_id",item.optString("id",""));
        play.putExtra("content_type",item.optString("contentType",""));
        try{startActivity(play);}catch(Exception e){showInfo("无法播放","此资源暂时无法启动播放器。");}
      });
      LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(5);libraryList.addView(card,cp);shown++;
    }
    if(shown>0 && rows.size()>shown){
      TextView more=label("加载更多（剩余 "+(rows.size()-shown)+" 条）",14,true,Color.rgb(169,199,241));
      more.setGravity(Gravity.CENTER);
      more.setFocusable(true);more.setClickable(true);more.setBackground(shape(panel2,12));
      more.setOnFocusChangeListener((v,focused)->v.setBackground(shape(focused?Color.rgb(35,67,108):panel2,12)));
      more.setOnClickListener(v->{libraryVisibleLimit+=LIBRARY_PAGE_SIZE;renderLibrary();more.requestFocus();});
      LinearLayout.LayoutParams moreLp=new LinearLayout.LayoutParams(-1,dp(48));moreLp.topMargin=dp(8);libraryList.addView(more,moreLp);
    }
    int officialPortalShown=renderOfficialCategoryPortals(currentCategory,query);
    if(shown==0 && officialPortalShown==0){
      LinearLayout empty=new LinearLayout(this);empty.setOrientation(LinearLayout.VERTICAL);
      empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(16),dp(18),dp(16));
      empty.setBackground(shape(panel,14));
      TextView title=label(query.isEmpty()?"暂无可播放内容":"没有找到匹配内容",17,true,fg);
      title.setGravity(Gravity.CENTER);empty.addView(title);
      if(!currentCategory.equals("电视直播")&&!currentCategory.equals("节目回放")){
        TextView hint=label("内容通过免费、授权、地区和实际播放核验后自动显示",12,false,muted);
        hint.setGravity(Gravity.CENTER);hint.setPadding(0,dp(6),0,0);empty.addView(hint);
      }
      libraryList.addView(empty,new LinearLayout.LayoutParams(-1,dp(104)));
    }
  }

  private java.util.Set<String> savedSet(String key){
    java.util.Set<String> value=getSharedPreferences(PREFS,MODE_PRIVATE).getStringSet(key,new java.util.HashSet<>());
    return new java.util.HashSet<>(value);
  }
  private boolean isFavorite(String id){return !id.isEmpty()&&savedSet("favorites").contains(id);}
  private boolean isInRecent(String id){return !id.isEmpty()&&savedSet("recent").contains(id);}
  private void toggleFavorite(String id){
    if(id.isEmpty())return;
    java.util.Set<String> set=savedSet("favorites");
    if(set.contains(id))set.remove(id);else set.add(id);
    getSharedPreferences(PREFS,MODE_PRIVATE).edit().putStringSet("favorites",set).apply();
    if("收藏".equals(currentCategory))renderLibrary();
  }
  private void saveRecent(String id){
    if(id.isEmpty())return;
    java.util.Set<String> set=savedSet("recent");
    set.remove(id);set.add(id);
    while(set.size()>60){java.util.Iterator<String> it=set.iterator();if(it.hasNext()){it.next();it.remove();}}
    getSharedPreferences(PREFS,MODE_PRIVATE).edit().putStringSet("recent",set).apply();
  }
  private java.util.ArrayList<String> navigationItems(){
    java.util.ArrayList<String> items=new java.util.ArrayList<>();
    for(String item:defaultNav)if(!items.contains(item))items.add(item);
    for(int i=0;i<catalogCategories.length();i++){
      String category=catalogCategories.optString(i,"");
      if(!category.isEmpty()&&!items.contains(category))items.add(category);
    }
    return items;
  }
  private boolean isFixedNav(String item){
    return "首页".equals(item)||"电视直播".equals(item)||"节目回放".equals(item)||"曼婷音乐".equals(item)
      ||"官方入口".equals(item)||"收藏".equals(item)||"观看记录".equals(item)||"设置".equals(item);
  }
  private void renderOfficialPortals(){
    String query=search==null?"":search.getText().toString().trim().toLowerCase();
    java.util.LinkedHashMap<String,java.util.ArrayList<JSONObject>> groups=new java.util.LinkedHashMap<>();
    for(int i=0;i<catalogItems.length();i++){
      JSONObject item=catalogItems.optJSONObject(i);
      if(item==null||!historicalContentAllowed(item)||!item.optBoolean("portalVerified",false))continue;
      if(!"official_portal".equals(item.optString("sourceType","")))continue;
      String url=item.optString("url","").trim();
      if(!url.startsWith("https://"))continue;
      if(!groups.containsKey(url))groups.put(url,new java.util.ArrayList<JSONObject>());
      groups.get(url).add(item);
    }
    int shown=0;
    for(java.util.Map.Entry<String,java.util.ArrayList<JSONObject>> entry:groups.entrySet()){
      String url=entry.getKey();
      java.util.ArrayList<JSONObject> items=entry.getValue();
      JSONObject first=items.get(0);
      String category=first.optString("category","官方");
      String title;
      if(category.contains("CCTV")||category.contains("中央"))title="央视直播官方入口";
      else if(category.contains("香港"))title="香港频道官方入口";
      else if(category.contains("地方"))title="地方频道官方入口";
      else title=category+"官方入口";
      String detail=first.optString("description","请以官方页面实际提供的节目和播放权限为准。");
      String hay=(title+" "+category+" "+detail+" "+url).toLowerCase();
      if(!query.isEmpty()&&!hay.contains(query))continue;
      LinearLayout card=new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setPadding(dp(18),dp(12),dp(18),dp(12));
      card.setBackground(shape(panel,12));
      card.setFocusable(true);card.setClickable(true);
      TextView name=label(title,17,true,fg);
      card.addView(name,new LinearLayout.LayoutParams(-1,dp(34)));
      TextView count=label("包含 "+items.size()+" 条频道/地区入口记录",12,true,Color.rgb(255,211,137));
      card.addView(count,new LinearLayout.LayoutParams(-1,dp(24)));
      TextView desc=label(detail,12,false,muted);
      card.addView(desc,new LinearLayout.LayoutParams(-1,-2));
      TextView address=label(url,10,false,Color.rgb(125,164,210));
      card.addView(address,new LinearLayout.LayoutParams(-1,dp(24)));
      card.setOnFocusChangeListener((v,focused)->v.setBackground(shape(focused?Color.rgb(35,67,108):panel,12)));
      card.setOnClickListener(v->{
        try{
          Intent intent=new Intent(this,OfficialPortalActivity.class);
          intent.putExtra("url",url);
          intent.putExtra("title",title);
          startActivity(intent);
        }catch(Exception e){showInfo("无法打开","官方页面暂时无法打开，请检查系统 WebView 是否可用。");}
      });
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
      lp.bottomMargin=dp(8);
      libraryList.addView(card,lp);
      shown++;
    }
    if(shown==0){
      TextView empty=label(query.isEmpty()?"暂时没有可用的官方网页入口":"没有找到匹配入口",15,true,fg);
      empty.setGravity(Gravity.CENTER);
      empty.setBackground(shape(panel,12));
      libraryList.addView(empty,new LinearLayout.LayoutParams(-1,dp(92)));
    }
  }

  private boolean hasPlayableCategory(String category){
    for(int i=0;i<catalogItems.length();i++){
      JSONObject item=catalogItems.optJSONObject(i);
      if(category.equals(item.optString("category","")) &&
          (verifiedPlayable(item) || (item.optBoolean("portalVerified",false)
            && item.optBoolean("showInCategory",false)
            && "official_portal".equals(item.optString("sourceType",""))))) return true;
    }
    return false;
  }

  private int renderOfficialCategoryPortals(String category,String query){
    if(category==null||category.isEmpty())return 0;
    boolean showOnHome = "首页".equals(category);
    int count=0;
    for(int i=0;i<catalogItems.length();i++){
      JSONObject item=catalogItems.optJSONObject(i);
      if(item==null || (!showOnHome && !category.equals(item.optString("category","")))
          || !item.optBoolean("portalVerified",false)
          || !item.optBoolean("showInCategory",false)
          || !"official_portal".equals(item.optString("sourceType","")))continue;
      String title=item.optString("title","官方内容");
      String detail=item.optString("description","请以版权方官方播放器及地区规则为准。");
      String hay=(title+" "+detail+" "+item.optString("providerChannel","")).toLowerCase();
      if(!query.isEmpty()&&!hay.contains(query))continue;
      String url=item.optString("url","").trim();
      if(!url.startsWith("https://"))continue;
      LinearLayout card=new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setPadding(dp(18),dp(12),dp(18),dp(12));
      card.setBackground(shape(panel,12));
      card.setFocusable(true);card.setClickable(true);
      card.addView(label(title,17,true,fg),new LinearLayout.LayoutParams(-1,dp(36)));
      TextView source=label("版权方官方内容 · 官方播放器 · 地区限制由平台执行",11,true,Color.rgb(255,211,137));
      card.addView(source,new LinearLayout.LayoutParams(-1,dp(24)));
      TextView desc=label(detail,12,false,muted);
      card.addView(desc,new LinearLayout.LayoutParams(-1,-2));
      if(item.optBoolean("platformAdsMayAppear",false)){
        TextView platform=label("提示：官方平台可能播放其自有广告；曼婷不插入广告，也不屏蔽官方播放器内容。",11,false,muted);
        platform.setPadding(0,dp(6),0,0);
        card.addView(platform,new LinearLayout.LayoutParams(-1,-2));
      }
      card.setOnFocusChangeListener((v,focused)->v.setBackground(shape(focused?Color.rgb(35,67,108):panel,12)));
      card.setOnClickListener(v->{
        try{
          Intent intent=new Intent(this,OfficialPortalActivity.class);
          intent.putExtra("url",url);
          intent.putExtra("title",title);
          startActivity(intent);
        }catch(Exception e){showInfo("无法打开","官方播放器暂时无法打开，请检查网络或系统 WebView。");}
      });
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
      lp.bottomMargin=dp(8);
      libraryList.addView(card,lp);
      count++;
    }
    return count;
  }

  private void selectNav(String item){
    if(item.equals("曼婷音乐")){try{startActivity(new Intent(this,MusicActivity.class));}catch(Exception e){showInfo("无法打开","曼婷音乐暂时无法打开。");}return;}
    if(item.equals("直播源")){try{startActivity(new Intent(this,SourceManagerActivity.class));}catch(Exception e){showInfo("无法打开","直播源管理暂时无法打开。");}return;}
    if(item.equals("软件中心")){try{startActivity(new Intent(this,AppCenterActivity.class));}catch(Exception e){showInfo("无法打开","软件中心暂时无法打开。");}return;}
    if(item.equals("AV")){
      if(!adultCategoryEnabled){showInfo("分类暂未开放","AV 分类默认隐藏，待管理员在云端开启后显示。");return;}
      new AlertDialog.Builder(this).setTitle("成年人内容提示").setMessage("此分类仅供达到所在地法定成年年龄的用户访问。请确认你已达到法定成年年龄，并遵守当地法律及内容平台规则。当前版本仅预留分类入口，尚未配置内容源。")
        .setNegativeButton("取消",null).setPositiveButton("我已成年，继续",(d,w)->openCategory("AV")).show();return;
    }
    openCategory(item);
  }
  private String resolveModuleForCategory(String item){
    if ("电视直播".equals(item)) return RuntimeModuleManager.LIVE;
    if ("首页".equals(item) || "节目回放".equals(item)) return RuntimeModuleManager.VOD;
    boolean hasLive=false, hasVod=false;
    for(int i=0;i<catalogItems.length();i++){
      JSONObject entry=catalogItems.optJSONObject(i);
      if(entry==null || !item.equals(entry.optString("category",""))) continue;
      String type=entry.optString("contentType","");
      if("live".equals(type)) hasLive=true;
      else if("vod".equals(type) || "replay".equals(type)) hasVod=true;
    }
    return hasLive && !hasVod ? RuntimeModuleManager.LIVE : RuntimeModuleManager.VOD;
  }

  private void openCategory(String item){
    String targetModule=resolveModuleForCategory(item);
    RuntimeModuleManager.activate(this,targetModule);
    boolean contentPage=!"设置".equals(item)&&!"官方入口".equals(item);
    if(contentPage&&!CatalogCacheStore.isFresh(this,6L*60L*60L*1000L)) refreshCatalog(false);
    currentCategory=item;
    libraryVisibleLimit=LIBRARY_PAGE_SIZE;
    if(item.equals("设置")){showSettings();return;}
    if(pageTitle!=null)pageTitle.setText("首页".equals(item)?"曼婷专享港剧":item);
    if(libraryHeading!=null)libraryHeading.setText("首页".equals(item)?"为你精选":item);
    if(librarySubheading!=null)librarySubheading.setText("");
    applyPageMode(item);
    renderLibrary();
    if(selectedNav!=null)selectedNav.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);
    for(int i=0;i<sideNav.getChildCount();i++){
      View c=sideNav.getChildAt(i);
      if(c instanceof ScrollView){
        LinearLayout l=(LinearLayout)((ScrollView)c).getChildAt(0);
        for(int j=0;j<l.getChildCount();j++){
          TextView v=(TextView)l.getChildAt(j);
          boolean active=v.getText().toString().endsWith(item);
          v.setBackground(shape(active?Color.rgb(27,91,164):panel2,12));
          v.setTypeface(Typeface.DEFAULT,active?Typeface.BOLD:Typeface.NORMAL);
          if(active)selectedNav=v;
        }
      }
    }
  }
  private void applyPageMode(String item){
    if(page==null||page.getChildCount()<2)return;
    View child=page.getChildAt(1);
    if(!(child instanceof ScrollView))return;
    View body=((ScrollView)child).getChildAt(0);
    if(!(body instanceof LinearLayout))return;
    LinearLayout content=(LinearLayout)body;
    boolean home="首页".equals(item);
    // The first eight rows are the home-only hero, ad slot, trends, owner panel and category strip.
    for(int i=0;i<content.getChildCount()&&i<5;i++)
      content.getChildAt(i).setVisibility(home?View.VISIBLE:View.GONE);
  }
  private void showSettings(){
    boolean analyticsEnabled=getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false);
    String[] options={
      "选择应用壁纸","直播源管理","软件中心","代理订阅设置",
      "匿名使用统计（"+(analyticsEnabled?"已开启":"默认关闭")+"）",
      "长期记忆中心","曼婷智能助手","跨设备投屏接收器",
      "从相册自定义壁纸","恢复内置壁纸"
    };
    new AlertDialog.Builder(this).setTitle("设置").setItems(options,(d,which)->{
      if(which==1){try{startActivity(new Intent(this,SourceManagerActivity.class));}catch(Exception e){showInfo("无法打开","直播源管理暂时无法打开。");}return;}
      if(which==2){try{startActivity(new Intent(this,AppCenterActivity.class));}catch(Exception e){showInfo("无法打开","软件中心暂时无法打开。");}return;}
      if(which==3){try{startActivity(new Intent(this,ProxySubscriptionActivity.class));}catch(Exception e){showInfo("无法打开","代理订阅设置暂时无法打开。");}return;}
      if(which==5){try{startActivity(new Intent(this,MemoryCenterActivity.class));}catch(Exception e){showInfo("无法打开","长期记忆中心暂时无法打开。");}return;}
      if(which==6){try{startActivity(new Intent(this,ChatAssistantActivity.class));}catch(Exception e){showInfo("无法打开","智能助手暂时无法打开。");}return;}
      if(which==7){try{startActivity(new Intent(this,CastReceiverActivity.class));}catch(Exception e){showInfo("无法打开","投屏接收器暂时无法打开。");}return;}
      if(which==8){
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("image/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(pick,REQUEST_CUSTOM_WALLPAPER);}catch(Exception e){showInfo("无法打开","当前设备无法打开图片选择器。");}
        return;
      }
      if(which==9){
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().remove(CUSTOM_WALL_KEY).apply();
        rootView.setBackgroundColor(bg());applyHeroWallpaper();
        showInfo("已恢复内置壁纸","已恢复当前主题的内置背景。");
        return;
      }
      if(which==4){
        boolean enabled=!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false);
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("analytics_opt_in",enabled).apply();
        if(enabled){reportAnalytics("open","");scheduleHeartbeat();}
        showInfo("隐私设置",enabled?"已开启匿名使用统计。设备标识会在服务端哈希处理，用于汇总活跃设备和使用情况。":"已关闭匿名使用统计，不再上传设备活跃和搜索记录。");
        return;
      }
      String[] walls=new String[WALL_NAMES.length];
      for(int i=0;i<WALL_NAMES.length;i++)walls[i]=WALL_NAMES[i]+(i==wallpaperIndex?"  ✓":"");
      new AlertDialog.Builder(this).setTitle("选择应用壁纸").setItems(walls,(wd,index)->{
        wallpaperIndex=index;
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putInt(WALL_KEY,index).apply();
        rootView.setBackgroundColor(bg());applyHeroWallpaper();
        showInfo("壁纸已切换","当前壁纸："+WALL_NAMES[index]+"。设置会保存在本机，不需要重新安装。");
      }).setNegativeButton("取消",null).show();
    }).setNegativeButton("取消",null).show();
  }
  private void applyCustomWallpaper(){
    String saved=getSharedPreferences(PREFS,MODE_PRIVATE).getString(CUSTOM_WALL_KEY,"");
    if(saved==null||saved.isEmpty()||rootView==null)return;
    try{
      Uri uri=Uri.parse(saved);
      android.graphics.Bitmap bitmap;
      try(java.io.InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in);}
      if(bitmap==null)return;
      BitmapDrawable wallpaper=new BitmapDrawable(getResources(),bitmap);
      wallpaper.setGravity(Gravity.FILL);
      rootView.setBackground(wallpaper);
      if(heroView!=null){
        BitmapDrawable heroWallpaper=new BitmapDrawable(getResources(),bitmap);
        heroWallpaper.setGravity(Gravity.FILL);
        heroView.setBackground(heroWallpaper);
      }
    }catch(Exception ignored){ }
  }

  @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
    super.onActivityResult(requestCode,resultCode,data);
    if(requestCode!=REQUEST_CUSTOM_WALLPAPER||resultCode!=RESULT_OK||data==null||data.getData()==null)return;
    Uri uri=data.getData();
    try{
      getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
      getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(CUSTOM_WALL_KEY,uri.toString()).apply();
      applyCustomWallpaper();
      showInfo("自定义壁纸已应用","已使用你选择的图片作为应用背景。以后重新打开应用仍会保留；可在设置中恢复内置壁纸。");
    }catch(Exception e){showInfo("应用失败","无法读取这张图片，请换一张图片再试。");}
  }

  private void showInfo(String title,String message){new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("知道了",(d,w)->d.dismiss()).show();}

  private void refreshCatalog(boolean manual){
    if(!manual && CatalogCacheStore.isFresh(this,6L*60L*60L*1000L)) return;
    if(catalogRefreshInFlight)return;
    catalogRefreshInFlight=true;
    if(syncLabel!=null)syncLabel.setText("  …  正在更新  ");
    Thread worker=new Thread(()->{
      HttpURLConnection c=null;
      try{
        String source = cloudApiBase.isEmpty() ? CATALOG_URL : cloudApiBase + "/api/catalog";
        if(!source.startsWith("https://"))throw new Exception("Catalog URL must use HTTPS");
        c=(HttpURLConnection)new URL(source).openConnection();c.setRequestMethod("GET");c.setConnectTimeout(7000);c.setReadTimeout(7000);
        c.setInstanceFollowRedirects(false);
        String etag=CatalogCacheStore.etag(this);
        String modified=CatalogCacheStore.lastModified(this);
        if(!etag.isEmpty())c.setRequestProperty("If-None-Match",etag);
        if(!modified.isEmpty())c.setRequestProperty("If-Modified-Since",modified);
        int code=c.getResponseCode();
        if(code==304){
          CatalogCacheStore.touch(this);
          main.post(()->{if(syncLabel!=null)syncLabel.setText("  ✓  本地片库有效  ");});
          return;
        }
        if(code<200||code>=300)throw new Exception("HTTP "+code);
        int declaredLength=c.getContentLength();
        if(declaredLength>2*1024*1024)throw new Exception("Catalog too large");
        java.io.InputStream input=c.getInputStream();
        java.io.ByteArrayOutputStream output=new java.io.ByteArrayOutputStream();
        byte[] buffer=new byte[8192];int count;int total=0;
        while((count=input.read(buffer))!=-1){total+=count;if(total>2*1024*1024)throw new Exception("Catalog too large");output.write(buffer,0,count);}
        input.close();String json=new String(output.toByteArray(),"UTF-8");
        new JSONObject(json);
        CatalogCacheStore.save(this,json,c.getHeaderField("ETag"),c.getHeaderField("Last-Modified"));
        main.post(()->{parseCatalog(json,true);if(syncLabel!=null)syncLabel.setText("  ✓  已更新  ");if(manual)showInfo("片库更新完成","目录已保存到本机；下次进入时优先复用缓存，只有内容过期或变化时才更新。");});
      }catch(Exception e){main.post(()->{if(syncLabel!=null)syncLabel.setText("  ↻  使用本地片库  ");if(manual)showInfo("暂时无法连接","云端目录暂时无法访问。应用继续使用本机上次成功保存的目录；请稍后再试。");});}
      finally{if(c!=null)c.disconnect();catalogRefreshInFlight=false;}
    },"Manting-Catalog-Refresh");worker.setDaemon(true);worker.setPriority(Thread.MIN_PRIORITY);worker.start();
  }

  private String deviceId(){
    android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);
    String id=p.getString("analytics_device_id","");
    if(id.isEmpty()){id=java.util.UUID.randomUUID().toString();p.edit().putString("analytics_device_id",id).apply();}
    return id;
  }
  private void reportAnalytics(String event,String contentId){
    if(!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false))return;
    if(cloudApiBase==null||cloudApiBase.isEmpty())return;
    Thread t=new Thread(()->{
      HttpURLConnection c=null;
      try{
        JSONObject data=new JSONObject();data.put("deviceId",deviceId());data.put("event",event);data.put("contentId",contentId);data.put("version","2.0-cloud");
        c=(HttpURLConnection)new URL(cloudApiBase+"/api/analytics").openConnection();c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setRequestProperty("Content-Type","application/json; charset=utf-8");
        c.getOutputStream().write(data.toString().getBytes("UTF-8"));c.getInputStream().close();
      }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
    });t.setDaemon(true);t.start();
  }
  private void reportSearch(String term){
    // Search terms are diagnostic data: never upload unless the user explicitly opted in.
    if(!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false))return;
    if(cloudApiBase==null||cloudApiBase.isEmpty())return;
    String cleaned=term.trim();if(cleaned.length()<2)return;
    Thread t=new Thread(()->{HttpURLConnection c=null;try{JSONObject data=new JSONObject();data.put("query",cleaned);data.put("deviceId",deviceId());c=(HttpURLConnection)new URL(cloudApiBase+"/api/search").openConnection();c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.getOutputStream().write(data.toString().getBytes("UTF-8"));c.getInputStream().close();}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}});t.setDaemon(true);t.start();
  }
  private void scheduleHeartbeat(){
    if(!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false))return;
    main.postDelayed(new Runnable(){public void run(){if(getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("analytics_opt_in",false)){reportAnalytics("heartbeat","");scheduleHeartbeat();}}},5*60*1000);
  }

  private void parseCatalog(String raw,boolean refreshUi){
    try{JSONObject root=new JSONObject(raw);JSONArray items=root.optJSONArray("items");JSONArray cats=root.optJSONArray("categories");
      catalogItems=items==null?new JSONArray():items;catalogCategories=cats==null?new JSONArray():cats;
      hotRecommendations=root.optJSONArray("hotRecommendations")==null?new JSONArray():root.optJSONArray("hotRecommendations");
      featuredPanel=root.optJSONObject("featuredPanel")==null?new JSONObject():root.optJSONObject("featuredPanel");
      adConfig=root.optJSONObject("advertising")==null?new JSONObject():root.optJSONObject("advertising");
      adultCategoryEnabled=root.optBoolean("adultCategoryEnabled",false);
      cloudApiBase=root.optString("cloudApiBase","").replaceAll("/+$","");
      if(refreshUi){rebuildNavigation();rebuildCategories();renderTrending();renderAdConfig();renderOwnerPanel();renderLibrary();}
      renderAdConfig();
      if(!cloudApiBase.isEmpty())reportAnalytics("heartbeat","");
    }catch(Exception ignored){}
  }
  @Override protected void onResume(){
    super.onResume();
    ResourceGovernor.get(this).onAppForeground();
    renderLibrary();
  }
  @Override public boolean onKeyDown(int keyCode,KeyEvent event){if(keyCode==KeyEvent.KEYCODE_VOICE_ASSIST||keyCode==KeyEvent.KEYCODE_ASSIST){try{startActivity(new Intent(this,ChatAssistantActivity.class));return true;}catch(Exception ignored){}}if(keyCode==KeyEvent.KEYCODE_BACK){if(!"首页".equals(currentCategory)){selectNav("首页");return true;}}return super.onKeyDown(keyCode,event);}
}
