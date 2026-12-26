package com.manting.drama;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** Android TV music library. Only verified free, authorized tracks are rendered. */
public class MusicActivity extends Activity {
    private final int background = Color.rgb(5, 13, 29);
    private final int panel = Color.rgb(13, 27, 50);
    private final int panel2 = Color.rgb(18, 37, 66);
    private final int foreground = Color.rgb(244, 247, 255);
    private final int muted = Color.rgb(155, 174, 201);
    private LinearLayout root, list;
    private EditText search;
    private TextView status;
    private JSONObject config;
    private String currentQuery = "";
    private ArrayList<JSONObject> tracks = new ArrayList<>();

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView label(String text, int size, boolean bold, int color) {
        TextView v = new TextView(this); v.setText(text); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        buildUi();
        config = MusicConfigStore.loadCached(this);
        renderTracks();
        refreshConfig(false);
    }

    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(28), dp(20), dp(28), dp(18)); root.setBackgroundColor(background);
        LinearLayout header = new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹  返回", 16, true, foreground); back.setFocusable(true); back.setClickable(true);
        back.setPadding(dp(12), 0, dp(18), 0); back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(-2, dp(46)));
        TextView title = label("曼婷音乐", 25, true, foreground);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(46), 1));
        TextView refresh = label("↻ 更新音乐库", 14, true, foreground);
        refresh.setGravity(Gravity.CENTER); refresh.setFocusable(true); refresh.setClickable(true);
        refresh.setPadding(dp(16), 0, dp(16), 0); refresh.setBackground(shape(panel2, 12));
        refresh.setOnClickListener(v -> refreshConfig(true));
        header.addView(refresh, new LinearLayout.LayoutParams(-2, dp(42)));
        root.addView(header);

        TextView subtitle = label("免费 · 无会员 · 国内直连优先 · 全球合规来源备用", 13, false, muted);
        LinearLayout.LayoutParams sub = new LinearLayout.LayoutParams(-1, dp(34)); sub.topMargin = dp(4); root.addView(subtitle, sub);
        search = new EditText(this); search.setSingleLine(true); search.setTextSize(15);
        search.setTextColor(foreground); search.setHintTextColor(muted); search.setHint("搜索已核验的免费歌曲");
        search.setPadding(dp(16), 0, dp(16), 0); search.setBackground(shape(panel2, 14));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(46)); sp.topMargin = dp(8); root.addView(search, sp);
        status = label("正在读取音乐配置…", 12, false, muted);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, dp(32)); st.topMargin = dp(4); root.addView(status, st);
        ScrollView scroll = new ScrollView(this); list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.topMargin = dp(8); root.addView(scroll, lp);
        setContentView(root);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { currentQuery = s.toString().trim().toLowerCase(Locale.ROOT); renderTracks(); }
            public void afterTextChanged(Editable e) { }
        });
    }

    private void refreshConfig(boolean userRequested) {
        status.setText("正在检查免费音乐配置…");
        MusicConfigStore.refresh(this, (value, network, message) -> {
            config = value;
            tracks = MusicConfigStore.approvedTracks(config);
            renderTracks();
            String checked = MusicConfigStore.lastUpdated(this) > 0
                ? new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(MusicConfigStore.lastUpdated(this))) : "尚未更新";
            status.setText(message + "  ·  " + tracks.size() + " 首已核验歌曲  ·  " + checked);
            if (userRequested && value == null) status.setText("暂时无法取得音乐配置，请检查网络后重试。");
        });
    }

    private void renderTracks() {
        if (list == null) return;
        list.removeAllViews();
        tracks = MusicConfigStore.approvedTracks(config);
        int count = 0;
        for (JSONObject track : tracks) {
            String title = track.optString("title", "");
            String artist = track.optString("artist", "未知艺术家");
            String haystack = (title + " " + artist + " " + track.optString("album", "")).toLowerCase(Locale.ROOT);
            if (!currentQuery.isEmpty() && !haystack.contains(currentQuery)) continue;
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(8), dp(16), dp(8)); row.setBackground(shape(panel, 12));
            TextView icon = label("♫", 26, true, Color.rgb(105, 175, 255)); icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(dp(54), dp(54)));
            LinearLayout text = new LinearLayout(this); text.setOrientation(LinearLayout.VERTICAL);
            text.addView(label(title, 16, true, foreground));
            text.addView(label(artist + "  ·  免费授权播放", 12, false, muted));
            row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            TextView play = label("▶ 播放", 14, true, foreground); play.setGravity(Gravity.CENTER);
            play.setPadding(dp(14), 0, dp(14), 0); play.setBackground(shape(panel2, 10));
            play.setFocusable(true); play.setClickable(true);
            play.setOnClickListener(v -> startTrack(track));
            row.addView(play, new LinearLayout.LayoutParams(-2, dp(40)));
            row.setFocusable(true); row.setOnClickListener(v -> startTrack(track));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(76)); rp.bottomMargin = dp(7); list.addView(row, rp);
            count++;
        }
        if (count == 0) {
            TextView empty = label(currentQuery.isEmpty()
                ? "目前还没有通过免费、授权和实际可用性核验的歌曲。\n我们不会展示收费歌曲，也不会用未经授权的来源填充曲库。"
                : "没有找到符合条件的免费歌曲。", 16, false, muted);
            empty.setGravity(Gravity.CENTER); empty.setPadding(dp(24), dp(28), dp(24), dp(28));
            empty.setBackground(shape(panel, 14)); list.addView(empty, new LinearLayout.LayoutParams(-1, dp(150)));
        }
    }

    private void startTrack(JSONObject track) {
        Intent intent = new Intent(this, MusicPlaybackService.class);
        intent.setAction(MusicPlaybackService.ACTION_PLAY);
        intent.putExtra(MusicPlaybackService.EXTRA_URL, track.optString("streamUrl", ""));
        intent.putExtra(MusicPlaybackService.EXTRA_TITLE, track.optString("title", "曼婷音乐"));
        intent.putExtra(MusicPlaybackService.EXTRA_ARTIST, track.optString("artist", ""));
        intent.putExtra(MusicPlaybackService.EXTRA_TRACK_ID, track.optString("id", ""));
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
            else startService(intent);
        } catch (Exception e) {
            status.setText("无法启动后台音乐服务，请稍后重试。");
        }
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            Intent i = new Intent(this, MusicPlaybackService.class); i.setAction(MusicPlaybackService.ACTION_TOGGLE);
            startService(i); return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
