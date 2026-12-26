package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;

public class MainActivity extends Activity {
  private LinearLayout sideNav, page, categoryRow;
  private EditText search;
  private TextView statusTitle, statusBody, selectedNav;
  private String currentCategory = "首页";
  private final String[] navItems = {"首页","港剧","日剧","韩剧","韩国短剧","泰剧","国产剧","港台剧","AI短剧","电影","动漫","综艺","纪录片","收藏","观看记录","设置"};
  private final String[] categories = {"港剧","日剧","韩剧","泰剧","国产剧","电影","动漫","综艺","短剧"};
  private final int bg = Color.rgb(5, 13, 29);
  private final int panel = Color.rgb(13, 27, 50);
  private final int panel2 = Color.rgb(18, 37, 66);
  private final int fg = Color.rgb(244, 247, 255);
  private final int muted = Color.rgb(155, 174, 201);
  private final int accent = Color.rgb(48, 133, 242);

  private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

  private GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  private TextView label(String value, int size, boolean bold, int color) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setGravity(Gravity.CENTER_VERTICAL);
    if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    return t;
  }

  private void focusStyle(View v, boolean selected) {
    v.setBackground(shape(selected ? Color.rgb(27, 91, 164) : panel2, 12));
    v.setOnFocusChangeListener((view, focused) -> {
      view.setBackground(shape(focused ? Color.rgb(42, 115, 202) : (selected ? Color.rgb(27, 91, 164) : panel2), 12));
      view.setScaleX(focused ? 1.035f : 1f);
      view.setScaleY(focused ? 1.035f : 1f);
    });
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().getDecorView().setSystemUiVisibility(
      View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
      View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    buildShell();
  }

  private void buildShell() {
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.HORIZONTAL);
    root.setBackgroundColor(bg);
    root.setPadding(dp(18), dp(14), dp(18), dp(14));

    sideNav = new LinearLayout(this);
    sideNav.setOrientation(LinearLayout.VERTICAL);
    sideNav.setPadding(dp(8), dp(8), dp(8), dp(8));
    sideNav.setBackground(shape(panel, 18));
    root.addView(sideNav, new LinearLayout.LayoutParams(dp(178), -1));

    LinearLayout brand = new LinearLayout(this);
    brand.setOrientation(LinearLayout.VERTICAL);
    brand.setGravity(Gravity.CENTER);
    brand.setPadding(dp(8), dp(8), dp(8), dp(18));
    ImageView moon = new ImageView(this);
    moon.setImageResource(R.drawable.moon_launcher);
    moon.setScaleType(ImageView.ScaleType.CENTER_CROP);
    moon.setBackground(shape(panel2, 18));
    moon.setClipToOutline(true);
    LinearLayout.LayoutParams moonLp = new LinearLayout.LayoutParams(dp(62), dp(62));
    moonLp.bottomMargin = dp(8);
    brand.addView(moon, moonLp);
    TextView brandName = label("曼婷专享港剧", 18, true, fg);
    brandName.setGravity(Gravity.CENTER);
    brand.addView(brandName);
    TextView brandSub = label("亚洲影视 · 月光相伴", 10, false, muted);
    brandSub.setGravity(Gravity.CENTER);
    brand.addView(brandSub);
    sideNav.addView(brand);

    ScrollView navScroll = new ScrollView(this);
    LinearLayout navList = new LinearLayout(this);
    navList.setOrientation(LinearLayout.VERTICAL);
    navScroll.addView(navList);
    sideNav.addView(navScroll, new LinearLayout.LayoutParams(-1, 0, 1));
    for (String item : navItems) {
      TextView button = label(navGlyph(item) + "   " + item, 15, item.equals(currentCategory), fg);
      button.setPadding(dp(14), 0, dp(8), 0);
      button.setFocusable(true);
      button.setClickable(true);
      focusStyle(button, item.equals(currentCategory));
      button.setOnClickListener(v -> selectNav(item));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
      lp.bottomMargin = dp(5);
      navList.addView(button, lp);
      if (item.equals(currentCategory)) selectedNav = button;
    }

    page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setPadding(dp(20), dp(4), dp(4), dp(4));
    root.addView(page, new LinearLayout.LayoutParams(0, -1, 1));

    buildTopBar();
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(false);
    LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(0, dp(10), 0, dp(18));
    scroll.addView(body);
    page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

    buildHero(body);
    buildCategorySection(body);
    buildLibrarySection(body);

    setContentView(root);
    if (selectedNav != null) selectedNav.requestFocus();
  }

  private String navGlyph(String item) {
    if (item.equals("首页")) return "⌂";
    if (item.equals("收藏")) return "☆";
    if (item.equals("观看记录")) return "◷";
    if (item.equals("设置")) return "⚙";
    if (item.equals("电影")) return "▶";
    if (item.equals("动漫")) return "✦";
    return "▣";
  }

  private void buildTopBar() {
    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView pageTitle = label("发现好剧", 23, true, fg);
    top.addView(pageTitle, new LinearLayout.LayoutParams(0, dp(52), 1));
    search = new EditText(this);
    search.setSingleLine(true);
    search.setTextSize(14);
    search.setTextColor(fg);
    search.setHintTextColor(muted);
    search.setHint("搜索剧名、演员或关键词");
    search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    search.setPadding(dp(14), 0, dp(14), 0);
    search.setBackground(shape(panel2, 22));
    top.addView(search, new LinearLayout.LayoutParams(dp(270), dp(42)));
    TextView sync = label("  ↻  更新片库  ", 14, true, fg);
    sync.setGravity(Gravity.CENTER);
    sync.setFocusable(true);
    sync.setClickable(true);
    focusStyle(sync, false);
    sync.setOnClickListener(v -> showInfo("片库更新", "在线片库服务正在搭建。接入经过授权且实际可播放的目录后，这里就可以检查更新；更新目录不需要重新安装 APK。"));
    LinearLayout.LayoutParams syncLp = new LinearLayout.LayoutParams(-2, dp(42));
    syncLp.leftMargin = dp(12);
    top.addView(sync, syncLp);
    page.addView(top);
  }

  private void buildHero(LinearLayout body) {
    LinearLayout hero = new LinearLayout(this);
    hero.setOrientation(LinearLayout.HORIZONTAL);
    hero.setGravity(Gravity.CENTER_VERTICAL);
    hero.setPadding(dp(28), dp(18), dp(28), dp(18));
    GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
      new int[]{Color.rgb(17, 43, 83), Color.rgb(18, 37, 70), Color.rgb(30, 42, 77)});
    gradient.setCornerRadius(dp(18));
    hero.setBackground(gradient);

    LinearLayout copy = new LinearLayout(this);
    copy.setOrientation(LinearLayout.VERTICAL);
    TextView eyebrow = label("MOONLIGHT  ·  ASIAN CINEMA", 11, true, Color.rgb(169, 199, 241));
    copy.addView(eyebrow);
    TextView heading = label("好故事，\n在月光下相遇", 27, true, fg);
    heading.setPadding(0, dp(8), 0, dp(6));
    copy.addView(heading);
    TextView desc = label("港剧 · 日剧 · 韩剧 · 泰剧 · 电影 · 短剧", 13, false, muted);
    copy.addView(desc);
    TextView badge = label("  片库持续扩充中  ", 12, true, Color.WHITE);
    badge.setGravity(Gravity.CENTER);
    badge.setBackground(shape(accent, 16));
    LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, dp(30));
    badgeLp.topMargin = dp(12);
    copy.addView(badge, badgeLp);
    hero.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

    TextView moon = label("🌕", 78, true, Color.WHITE);
    moon.setGravity(Gravity.CENTER);
    hero.addView(moon, new LinearLayout.LayoutParams(dp(160), dp(150)));
    LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, dp(190));
    heroLp.bottomMargin = dp(18);
    body.addView(hero, heroLp);
  }

  private void buildCategorySection(LinearLayout body) {
    TextView heading = label("分类浏览", 19, true, fg);
    LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(-1, dp(34));
    h.bottomMargin = dp(8);
    body.addView(heading, h);
    HorizontalScrollView horizontal = new HorizontalScrollView(this);
    horizontal.setHorizontalScrollBarEnabled(false);
    categoryRow = new LinearLayout(this);
    categoryRow.setOrientation(LinearLayout.HORIZONTAL);
    horizontal.addView(categoryRow);
    for (String item : categories) {
      TextView tile = label(categoryGlyph(item) + "\n" + item, 15, true, fg);
      tile.setGravity(Gravity.CENTER);
      tile.setFocusable(true);
      tile.setClickable(true);
      tile.setBackground(shape(categoryColor(item), 13));
      tile.setOnFocusChangeListener((v, focused) -> {
        v.setBackground(shape(focused ? Color.rgb(49, 113, 191) : categoryColor(item), 13));
        v.setScaleX(focused ? 1.04f : 1f);
        v.setScaleY(focused ? 1.04f : 1f);
      });
      tile.setOnClickListener(v -> selectNav(item));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(112), dp(76));
      lp.rightMargin = dp(10);
      categoryRow.addView(tile, lp);
    }
    LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, dp(80));
    rowLp.bottomMargin = dp(20);
    body.addView(horizontal, rowLp);
  }

  private String categoryGlyph(String item) {
    if (item.equals("港剧")) return "港";
    if (item.equals("日剧")) return "桜";
    if (item.equals("韩剧")) return "한";
    if (item.equals("泰剧")) return "ไทย";
    if (item.equals("国产剧")) return "中";
    if (item.equals("电影")) return "◉";
    if (item.equals("动漫")) return "✦";
    if (item.equals("综艺")) return "★";
    return "短";
  }

  private int categoryColor(String item) {
    if (item.equals("港剧")) return Color.rgb(29, 91, 157);
    if (item.equals("日剧")) return Color.rgb(104, 66, 151);
    if (item.equals("韩剧")) return Color.rgb(151, 53, 91);
    if (item.equals("泰剧")) return Color.rgb(39, 118, 91);
    if (item.equals("国产剧")) return Color.rgb(154, 91, 39);
    if (item.equals("电影")) return Color.rgb(37, 86, 141);
    if (item.equals("动漫")) return Color.rgb(55, 79, 155);
    return Color.rgb(36, 115, 122);
  }

  private void buildLibrarySection(LinearLayout body) {
    LinearLayout headingRow = new LinearLayout(this);
    headingRow.setGravity(Gravity.CENTER_VERTICAL);
    TextView heading = label("为你精选", 19, true, fg);
    headingRow.addView(heading, new LinearLayout.LayoutParams(0, dp(36), 1));
    TextView count = label("只展示已验证可播放内容", 12, false, muted);
    headingRow.addView(count);
    body.addView(headingRow);

    LinearLayout empty = new LinearLayout(this);
    empty.setOrientation(LinearLayout.VERTICAL);
    empty.setGravity(Gravity.CENTER);
    empty.setPadding(dp(18), dp(22), dp(18), dp(22));
    empty.setBackground(shape(panel, 16));
    TextView icon = label("☾", 34, true, Color.rgb(255, 224, 165));
    icon.setGravity(Gravity.CENTER);
    empty.addView(icon, new LinearLayout.LayoutParams(-1, dp(48)));
    statusTitle = label("正在搭建在线片库", 18, true, fg);
    statusTitle.setGravity(Gravity.CENTER);
    empty.addView(statusTitle);
    statusBody = label("当前还没有通过实际播放验证的免费授权资源。\n片库接通后，新内容会在线增加，不必重新安装这个盒子。", 13, false, muted);
    statusBody.setGravity(Gravity.CENTER);
    statusBody.setPadding(0, dp(8), 0, 0);
    empty.addView(statusBody);
    LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(-1, dp(170));
    emptyLp.topMargin = dp(10);
    body.addView(empty, emptyLp);
  }

  private void selectNav(String item) {
    currentCategory = item;
    if (item.equals("设置")) {
      showInfo("设置", "当前版本先完成 TVBox 风格的固定外壳。在线片库地址、线路检测、播放器和自动更新将在后续阶段接入。");
      return;
    }
    if (item.equals("收藏") || item.equals("观看记录")) {
      showInfo(item, "这里会显示你的" + item + "。当前版本尚未接入真实片库和播放记录。");
      return;
    }
    statusTitle.setText(item.equals("首页") ? "正在搭建在线片库" : item + "片库正在准备中");
    statusBody.setText("当前分类暂时没有通过实际播放验证的免费授权资源。\n不会用失效链接、会员内容或虚假影视条目填充片库。");
    for (int i = 0; i < sideNav.getChildCount(); i++) {
      View child = sideNav.getChildAt(i);
      if (child instanceof ScrollView) {
        LinearLayout list = (LinearLayout)((ScrollView)child).getChildAt(0);
        for (int j = 0; j < list.getChildCount(); j++) {
          TextView v = (TextView)list.getChildAt(j);
          boolean active = v.getText().toString().endsWith(item);
          v.setBackground(shape(active ? Color.rgb(27, 91, 164) : panel2, 12));
          v.setTypeface(Typeface.DEFAULT, active ? Typeface.BOLD : Typeface.NORMAL);
        }
      }
    }
  }

  private void showInfo(String title, String message) {
    new AlertDialog.Builder(this).setTitle(title).setMessage(message)
      .setPositiveButton("知道了", (dialog, which) -> dialog.dismiss()).show();
  }

  @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_BACK) {
      if (!"首页".equals(currentCategory)) {
        selectNav("首页");
        return true;
      }
    }
    return super.onKeyDown(keyCode, event);
  }
}
