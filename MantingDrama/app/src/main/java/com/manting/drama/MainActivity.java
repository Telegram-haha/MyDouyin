package com.manting.drama;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.text.TextWatcher;
import android.text.Editable;
import java.util.*;

public class MainActivity extends Activity {
  private LinearLayout root, tabs, content;
  private EditText search;
  private String category = "精选";
  private final String[] categories = {
    "精选","港剧","日剧","韩剧","韩国短剧","泰剧","国产剧","港台剧",
    "AI小说短剧","AI玄幻短剧","AI科幻短剧","电影","动漫","综艺","纪录片","收藏"
  };
  private final int bg = Color.rgb(12,18,30), panel = Color.rgb(25,36,54);
  private final int fg = Color.WHITE, muted = Color.rgb(169,184,204), accent = Color.rgb(70,145,235);

  private TextView text(String value, int size, boolean bold, int color) {
    TextView v = new TextView(this);
    v.setText(value); v.setTextSize(size); v.setTextColor(color);
    if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    return v;
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().getDecorView().setSystemUiVisibility(
      View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
      View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    build();
  }

  private void build() {
    root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(30,20,30,18); root.setBackgroundColor(bg);

    TextView title = text("曼婷专享港剧",29,true,fg);
    root.addView(title);
    TextView subtitle = text("亚洲影视 · 免费正版 · 多线路优先",14,false,muted);
    subtitle.setPadding(0,3,0,14); root.addView(subtitle);

    search = new EditText(this);
    search.setSingleLine(true); search.setTextColor(fg); search.setHintTextColor(muted);
    search.setHint("搜索剧名、演员、题材"); search.setTextSize(17);
    search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    search.setPadding(16,0,16,0); search.setBackgroundColor(panel);
    root.addView(search,new LinearLayout.LayoutParams(-1,52));

    HorizontalScrollView sc = new HorizontalScrollView(this);
    sc.setHorizontalScrollBarEnabled(false);
    tabs = new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL);
    sc.addView(tabs); root.addView(sc);
    for (String c : categories) {
      Button b = new Button(this); b.setText(c); b.setAllCaps(false); b.setTextSize(14);
      b.setTextColor(fg); b.setOnClickListener(v -> selectCategory(c));
      tabs.addView(b);
    }

    ScrollView body = new ScrollView(this);
    content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(0,8,0,20); body.addView(content);
    root.addView(body,new LinearLayout.LayoutParams(-1,0,1));

    search.addTextChangedListener(new TextWatcher() {
      public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
      public void onTextChanged(CharSequence s,int start,int before,int count) { render(); }
      public void afterTextChanged(Editable e) {}
    });
    search.setOnEditorActionListener((v,action,event) -> { render(); return true; });
    setContentView(root);
    render();
  }

  private void selectCategory(String value) { category=value; render(); }

  private void render() {
    content.removeAllViews();
    TextView heading = text(category,24,true,fg);
    heading.setPadding(0,16,0,8); content.addView(heading);

    String q = search == null ? "" : search.getText().toString().trim();
    TextView rule = text("仅展示：当前可播放、免费、来源已核验的内容。需要会员、暂不可用或播放检测失败的条目不会出现在片库。",15,false,muted);
    rule.setPadding(0,0,0,16); content.addView(rule);

    LinearLayout status = new LinearLayout(this);
    status.setOrientation(LinearLayout.VERTICAL); status.setPadding(20,20,20,20);
    status.setBackgroundColor(panel);
    TextView empty = text(q.isEmpty() ? "正在建设可播放片库" : "没有找到已验证可播放的内容",19,true,fg);
    status.addView(empty);
    TextView detail = text(
      "港剧、日剧、韩剧、韩国短剧、泰剧、国产剧、AI小说短剧、AI生成短剧、电影、动漫、综艺和纪录片均已纳入分类规划。\n\n当前版本尚未接入经过验证的免费授权片源，因此不会用假链接或不可播放的条目填充列表。多线路播放将在接入真实片源后启用。",
      15,false,muted);
    detail.setPadding(0,10,0,0); status.addView(detail);
    content.addView(status,new LinearLayout.LayoutParams(-1,-2));

    TextView footer = text("片库更新规则：线路实际播放检测通过后才显示；失效线路自动下架，有备用线路时优先切换。",14,false,muted);
    footer.setPadding(0,18,0,0); content.addView(footer);
  }
}
