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
    private String sourceFilter = "all";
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
        LinearLayout tabs = new LinearLayout(this); tabs.setGravity(Gravity.CENTER_VERTICAL);
        addSourceTab(tabs, "全部来源", "all");
        addSourceTab(tabs, "国内音乐源", "domestic");
        addSourceTab(tabs, "海外音乐源", "overseas");
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, dp(42)); tp.topMargin = dp(2); root.addView(tabs, tp);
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
            MusicOfflineStore.purgeUnauthorized(this, config);
            MusicOfflineStore.cleanup(this, false);
            tracks = MusicConfigStore.approvedTracks(this, config);
            renderTracks();
            String checked = MusicConfigStore.lastUpdated(this) > 0
                ? new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(MusicConfigStore.lastUpdated(this))) : "尚未更新";
            status.setText(message + "  ·  " + tracks.size() + " 首已核验歌曲  ·  " + checked + "  ·  " + MusicConfigStore.healthSummary(this));
            if (userRequested && value == null) status.setText("暂时无法取得音乐配置，请检查网络后重试。");
        });
    }

    private void renderTracks() {
        if (list == null) return;
        list.removeAllViews();
        tracks = MusicConfigStore.approvedTracks(this, config);
        renderSourceDirectory();
        int count = 0;
        for (JSONObject track : tracks) {
            JSONObject source = MusicConfigStore.sourceForTrack(config, track);
            if (sourceFilter != null && !"all".equals(sourceFilter) && source != null) {
                boolean domesticTrack = "CN".equals(source.optString("regionCode", ""));
                if ("domestic".equals(sourceFilter) && !domesticTrack) continue;
                if ("overseas".equals(sourceFilter) && domesticTrack) continue;
            }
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
            String region = source == null ? "地区待核验" : source.optString("region", "地区待核验");
            String license = track.optString("license", "开放许可");
            text.addView(label(artist + "  ·  " + region + "  ·  " + license, 12, false, muted));
            row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            TextView play = label("▶ 播放", 14, true, foreground); play.setGravity(Gravity.CENTER);
            play.setPadding(dp(14), 0, dp(14), 0); play.setBackground(shape(panel2, 10));
            play.setFocusable(true); play.setClickable(true);
            play.setOnClickListener(v -> startTrack(track, null));
            row.addView(play, new LinearLayout.LayoutParams(-2, dp(40)));
            String offlinePath = MusicOfflineStore.savedPath(this, track.optString("id", ""));
            if (offlinePath != null) {
                TextView offline = label("离线播放", 12, true, foreground);
                offline.setGravity(Gravity.CENTER); offline.setPadding(dp(10), 0, dp(10), 0);
                offline.setBackground(shape(Color.rgb(30, 82, 75), 10)); offline.setFocusable(true); offline.setClickable(true);
                offline.setOnClickListener(v -> startTrack(track, offlinePath));
                LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, dp(40)); op.leftMargin = dp(8); row.addView(offline, op);
            } else if (track.optBoolean("offlineCachingAllowed", false)
                && MusicConfigStore.sourceForTrack(config, track) != null
                && MusicConfigStore.sourceForTrack(config, track).optBoolean("offlineCachingAllowed", false)) {
                TextView save = label("离线保存", 12, true, foreground);
                save.setGravity(Gravity.CENTER); save.setPadding(dp(10), 0, dp(10), 0);
                save.setBackground(shape(panel2, 10)); save.setFocusable(true); save.setClickable(true);
                save.setOnClickListener(v -> {
                    JSONObject offlineSource = MusicConfigStore.sourceForTrack(config, track);
                    save.setText("保存中…"); save.setEnabled(false);
                    MusicOfflineStore.save(this, track, offlineSource, (ok, message, local) -> {
                        status.setText(message);
                        renderTracks();
                    });
                });
                LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, dp(40)); op.leftMargin = dp(8); row.addView(save, op);
            }
            row.setFocusable(true); row.setOnClickListener(v -> startTrack(track, null));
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

    private void addSourceTab(LinearLayout tabs, String title, String filter) {
        TextView tab = label(title, 13, true, foreground);
        tab.setGravity(Gravity.CENTER); tab.setPadding(dp(14), 0, dp(14), 0);
        tab.setBackground(shape(panel2, 10)); tab.setFocusable(true); tab.setClickable(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(34)); p.rightMargin = dp(8);
        tabs.addView(tab, p);
        tab.setOnClickListener(v -> { sourceFilter = filter; renderTracks(); });
    }

    private void renderSourceDirectory() {
        if (config == null) return;
        org.json.JSONArray directory = config.optJSONArray("sourceDirectory");
        if (directory == null || directory.length() == 0) return;
        TextView heading = label("音乐来源目录 · 仅显示状态，不代表已获播放授权", 15, true, foreground);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, dp(38)); list.addView(heading, hp);
        for (int i = 0; i < directory.length(); i++) {
            JSONObject item = directory.optJSONObject(i);
            if (item == null) continue;
            String regionCode = item.optString("regionCode", "");
            boolean domestic = "CN".equals(regionCode);
            if ("domestic".equals(sourceFilter) && !domestic) continue;
            if ("overseas".equals(sourceFilter) && domestic) continue;
            String state = item.optString("status", "");
            String statusText;
            if ("official_app_only".equals(state)) statusText = "官方播放器使用 · 不接入直播放";
            else if ("excluded_direct_stream".equals(state)) statusText = "禁止直接热链 · 不接入";
            else if ("excluded_music_primary_use".equals(state)) statusText = "禁止音乐主内容播放 · 除非获书面许可";
            else if ("api_integration_candidate".equals(state)) statusText = "开放API候选 · 逐曲许可待核验";
            else if ("per_file_review".equals(state)) statusText = "逐文件许可核验 · 暂不可播放";
            else if ("closed".equals(state)) statusText = "平台已关闭 · 不可用";
            else if ("review_required".equals(state) || "permission_review".equals(state)) statusText = "授权待核验 · 暂不可播放";
            else statusText = "待审核";
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(8), dp(14), dp(8)); card.setBackground(shape(panel, 10));
            card.addView(label(item.optString("name", "音乐来源"), 14, true, foreground));
            card.addView(label(item.optString("region", "地区未知") + "  ·  " + statusText, 11, true, muted));
            card.addView(label(item.optString("note", ""), 11, false, muted));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = dp(6);
            list.addView(card, cp);
        }
        TextView trackHeading = label("已核验并可播放的歌曲", 15, true, foreground);
        LinearLayout.LayoutParams th = new LinearLayout.LayoutParams(-1, dp(38)); list.addView(trackHeading, th);
    }

    private void startTrack(JSONObject track, String localPath) {
        MusicOfflineStore.markPlayed(this, track.optString("id", ""));
        Intent intent = new Intent(this, MusicPlaybackService.class);
        intent.setAction(MusicPlaybackService.ACTION_PLAY);
        if (localPath != null) intent.putExtra(MusicPlaybackService.EXTRA_LOCAL_PATH, localPath);
        else intent.putExtra(MusicPlaybackService.EXTRA_URL, track.optString("streamUrl", ""));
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
