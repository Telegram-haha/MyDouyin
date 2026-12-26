package com.manting.drama;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Build;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.graphics.Color;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.net.Uri;
import android.database.Cursor;
import android.app.ActivityManager;
import android.os.StatFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Lightweight on-device assistant shell.
 * Text turns are stored only when the user has explicitly enabled local memory.
 */
public final class ChatAssistantActivity extends Activity {
    private static final int REQ_SPEECH = 7301;
    private static final int REQ_AUDIO = 7302;
    private static final String CATALOG_URL = "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-platform-foundation/MantingDrama/catalog/catalog.json";
    private LinearLayout transcript;
    private EditText input;
    private ScrollView scroll;
    private ConversationMemoryStore memory;
    private long conversationId = -1L;

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        memory = new ConversationMemoryStore(this);
        if (ConversationMemoryStore.isEnabled(this)) {
            conversationId = memory.startConversation("助手对话 " + System.currentTimeMillis());
        }
        build();
        addBubble("assistant", "你好，我是曼婷助手。你可以问我投影仪信息、香港频道目录，也可以查询指定城市天气。你也可以用文字继续交流。");
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(Color.rgb(7,16,31));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("曼婷智能助手");
        title.setTextSize(22); title.setTextColor(Color.WHITE);
        title.setTypeface(null, 1);
        bar.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button close = new Button(this); close.setText("返回"); close.setOnClickListener(v -> finish());
        bar.addView(close); root.addView(bar);

        scroll = new ScrollView(this);
        transcript = new LinearLayout(this); transcript.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(transcript);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this); input.setSingleLine(true); input.setTextSize(15);
        input.setTextColor(Color.WHITE); input.setHintTextColor(Color.LTGRAY);
        input.setHint("输入问题，例如：香港今天的天气");
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        controls.addView(input, new LinearLayout.LayoutParams(0, dp(50), 1));
        Button send = new Button(this); send.setText("发送");
        send.setOnClickListener(v -> submit());
        controls.addView(send);
        Button voice = new Button(this); voice.setText("语音");
        voice.setOnClickListener(v -> startSpeech());
        controls.addView(voice);
        root.addView(controls);
        setContentView(root);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEND) { submit(); return true; }
            return false;
        });
    }

    private void addBubble(String role, String message) {
        TextView bubble = new TextView(this);
        bubble.setText((role.equals("user") ? "你：\n" : "曼婷助手：\n") + message);
        bubble.setTextSize(15); bubble.setTextColor(Color.WHITE);
        bubble.setPadding(dp(14), dp(12), dp(14), dp(12));
        bubble.setBackgroundColor(role.equals("user") ? Color.rgb(25,75,130) : Color.rgb(20,39,65));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        transcript.addView(bubble, lp);
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void submit() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        addBubble("user", text);
        saveTurn("user", text);
        String lower = text.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "投影仪", "本机信息", "设备信息", "android版本", "内存", "存储", "型号", "cpu")) {
            answer("device", deviceInfo());
        } else if (containsAny(lower, "天气", "下雨", "温度")) {
            String city = extractCity(text);
            if (city == null) answer("assistant", "请告诉我城市名称，例如“香港今天的天气”或“东京明天会下雨吗”。");
            else fetchWeather(city, text);
        } else if (containsAny(lower, "香港频道", "香港电视台", "香港有哪些台", "哪些香港台", "港台电视", "新闻台")) {
            fetchChannels();
        } else if (containsAny(lower, "上次", "以前", "之前", "记得", "我喜欢")) {
            recall(text);
        } else if (containsAny(lower, "你好", "嗨", "早上好", "晚上好")) {
            answer("assistant", "你好！我可以帮你查设备信息、天气和已经核验的频道目录，也可以协助你在 APP 内寻找节目。");
        } else {
            answer("assistant", "我暂时还不能可靠理解这个问题。你可以试试问“我的投影仪是什么型号”“香港有哪些已核验频道”或“东京今天的天气”。");
        }
    }

    private void answer(String role, String value) {
        addBubble("assistant", value);
        saveTurn("assistant", value);
    }

    private void saveTurn(String role, String text) {
        if (!ConversationMemoryStore.isEnabled(this)) return;
        if (conversationId <= 0) conversationId = memory.startConversation("助手对话 " + System.currentTimeMillis());
        if (conversationId > 0) {
            final long id = conversationId;
            new Thread(() -> memory.appendMessage(id, role, text)).start();
        }
    }

    private void recall(String query) {
        if (!ConversationMemoryStore.isEnabled(this)) {
            answer("assistant", "长期记忆目前处于关闭状态。你可以在“设置 → 长期记忆中心”中阅读说明并主动开启。");
            return;
        }
        new Thread(() -> {
            String term = query.replaceAll("[？?，。,.！!]", " ").trim();
            if (term.length() > 12) term = term.substring(0, 12);
            java.util.List<ConversationMemoryStore.Message> rows = memory.searchMessages(term, 8);
            StringBuilder b = new StringBuilder();
            if (rows.isEmpty()) b.append("我在本机已保存的文字记录中没有找到足够相关的内容。");
            else {
                b.append("我找到这些历史记录（按关键词匹配）：\n");
                for (ConversationMemoryStore.Message m : rows) {
                    b.append(m.role.equals("user") ? "你：" : "助手：").append(m.text).append("\n");
                }
            }
            final String response = b.toString();
            runOnUiThread(() -> answer("assistant", response));
        }).start();
    }

    private String deviceInfo() {
        StringBuilder b = new StringBuilder();
        b.append("设备品牌：").append(Build.MANUFACTURER).append("\n");
        b.append("设备型号：").append(Build.MODEL).append("\n");
        b.append("Android：").append(Build.VERSION.RELEASE).append("（API ").append(Build.VERSION.SDK_INT).append("）\n");
        b.append("CPU ABI：");
        if (Build.SUPPORTED_ABIS != null) for (String abi : Build.SUPPORTED_ABIS) b.append(abi).append(" ");
        b.append("\n");
        try {
            ActivityManager am = (ActivityManager)getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            b.append("系统可用内存：").append(mi.availMem / (1024 * 1024)).append(" MB\n");
            b.append("系统总内存：").append(mi.totalMem / (1024 * 1024)).append(" MB\n");
        } catch (Exception ignored) { b.append("内存信息：系统未开放读取\n"); }
        try {
            StatFs fs = new StatFs(getFilesDir().getAbsolutePath());
            b.append("应用数据分区可用空间：").append(fs.getAvailableBytes() / (1024 * 1024)).append(" MB");
        } catch (Exception ignored) { b.append("存储信息：系统未开放读取"); }
        return b.toString();
    }

    private void fetchWeather(String city, String originalQuestion) {
        addBubble("assistant", "正在查询 " + city + " 的天气…");
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                String geo = "https://geocoding-api.open-meteo.com/v1/search?name=" +
                        URLEncoder.encode(city, "UTF-8") + "&count=1&language=zh&format=json";
                JSONObject g = new JSONObject(httpGet(geo));
                JSONArray results = g.optJSONArray("results");
                if (results == null || results.length() == 0) throw new Exception("找不到这个城市");
                JSONObject place = results.getJSONObject(0);
                double lat = place.getDouble("latitude"), lon = place.getDouble("longitude");
                String name = place.optString("name", city);
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat +
                        "&longitude=" + lon + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m&timezone=auto";
                JSONObject weather = new JSONObject(httpGet(url));
                JSONObject current = weather.getJSONObject("current");
                String reply = name + " 当前天气（" + current.optString("time") + "，当地时间）：\n" +
                        "气温：" + current.optString("temperature_2m") + "°C\n" +
                        "体感：" + current.optString("apparent_temperature") + "°C\n" +
                        "湿度：" + current.optString("relative_humidity_2m") + "%\n" +
                        "降水：" + current.optString("precipitation") + " mm\n" +
                        "风速：" + current.optString("wind_speed_10m") + " km/h\n" +
                        "来源：Open-Meteo。此为当前观测/模型数据，不代表未来预报。";
                runOnUiThread(() -> answer("assistant", reply));
            } catch (Exception e) {
                runOnUiThread(() -> answer("assistant", "暂时无法取得天气数据：" + e.getMessage() + "。请检查网络后重试。"));
            }
        }).start();
    }

    private String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(7000); c.setReadTimeout(7000); c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent", "MantingDrama/2.3");
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder b = new StringBuilder(); String line;
            while ((line = r.readLine()) != null) b.append(line);
            r.close();
            if (b.length() > 512 * 1024) throw new Exception("响应内容过大");
            return b.toString();
        } finally { c.disconnect(); }
    }

    private void fetchChannels() {
        addBubble("assistant", "正在读取频道目录并检查免费、授权和播放验证标记…");
        new Thread(() -> {
            try {
                JSONObject root = new JSONObject(httpGet(CATALOG_URL));
                JSONArray items = root.optJSONArray("items");
                StringBuilder b = new StringBuilder("频道目录核验结果：\n");
                int good = 0, portals = 0, unavailable = 0;
                if (items != null) for (int i=0;i<items.length();i++) {
                    JSONObject item = items.optJSONObject(i); if (item == null) continue;
                    boolean verified = item.optBoolean("freeVerified") &&
                            item.optBoolean("licenseVerified") &&
                            item.optBoolean("regionVerified") &&
                            item.optBoolean("regionAllowed") &&
                            item.optBoolean("playableVerified") &&
                            ("direct_stream".equals(item.optString("sourceType")) ||
                             "authorized_stream".equals(item.optString("sourceType")));
                    if (verified) {
                        good++;
                        if (good <= 15) b.append("• ").append(item.optString("name", item.optString("title","频道"))).append("（已标记可播放）\n");
                    } else if ("official_portal".equals(item.optString("sourceType"))) portals++;
                    else unavailable++;
                }
                b.append("\n已通过目录标记的频道：").append(good)
                 .append("\n仅官方网页入口：").append(portals)
                 .append("\n其他未核验/不可用：").append(unavailable)
                 .append("\n注意：目录标记不是实时播放测试；实际可用性仍需在目标地区和设备上播放验证。");
                String reply = b.toString();
                runOnUiThread(() -> answer("assistant", reply));
            } catch (Exception e) {
                runOnUiThread(() -> answer("assistant", "暂时无法读取最新频道目录。为避免误导，我不会把旧缓存或网页入口说成当前可播放频道。"));
            }
        }).start();
    }

    private String extractCity(String text) {
        String[] known = {"香港","东京","大阪","京都","札幌","横滨","名古屋","福冈","台北","澳门","新加坡","伦敦","纽约","上海","北京","广州","深圳","杭州","成都"};
        for (String city : known) if (text.contains(city)) return city;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([\\p{IsHan}]{2,8})").matcher(text);
        while (m.find()) {
            String v = m.group(1);
            if (!v.contains("天气") && !v.contains("今天") && !v.contains("明天") && !v.contains("温度")) return v;
        }
        return null;
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) if (text.contains(word.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    private void startSpeech() {
        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        launchRecognizer();
    }

    private void launchRecognizer() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "请说出你的问题");
            startActivityForResult(intent, REQ_SPEECH);
        } catch (Exception e) {
            Toast.makeText(this, "设备没有可用的语音识别服务，请使用文字输入。", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) launchRecognizer();
        else if (requestCode == REQ_AUDIO) Toast.makeText(this, "未授权麦克风，可继续使用文字助手。", Toast.LENGTH_LONG).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) { input.setText(results.get(0)); submit(); }
        }
    }

    @Override protected void onDestroy() {
        if (memory != null) memory.close();
        super.onDestroy();
    }
}
