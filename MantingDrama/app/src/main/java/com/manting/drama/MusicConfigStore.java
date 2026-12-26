package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Bounded, fail-closed remote music configuration. It downloads data only, never code. */
public final class MusicConfigStore {
    private static final String CONFIG_URL =
        "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-platform-foundation/remote-config/music-sources.json";
    private static final String PREFS = "manting_music_config";
    private static final String FILE_NAME = "music-config-v1.json";
    private static final String HEALTH_URL = "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-platform-foundation/remote-config/music-health.json";
    private static final String HEALTH_FILE_NAME = "music-health-v1.json";
    private static final int MAX_BYTES = 512 * 1024;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback { void onComplete(JSONObject config, boolean fromNetwork, String message); }

    private MusicConfigStore() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static File cacheFile(Context c) {
        File dir = new File(c.getApplicationContext().getFilesDir(), "music-config");
        if (!dir.exists() && !dir.mkdirs()) return null;
        return new File(dir, FILE_NAME);
    }

    public static JSONObject loadCached(Context c) {
        File file = cacheFile(c);
        if (file == null || !file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) return null;
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream((int) file.length())) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > MAX_BYTES) return null;
                out.write(buffer, 0, count);
            }
            JSONObject value = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            return validate(value) ? value : null;
        } catch (Exception ignored) { return null; }
    }


    private static File healthCacheFile(Context c) {
        File dir = new File(c.getApplicationContext().getFilesDir(), "music-config");
        if (!dir.exists() && !dir.mkdirs()) return null;
        return new File(dir, HEALTH_FILE_NAME);
    }

    public static JSONObject loadHealth(Context c) {
        File file = healthCacheFile(c);
        if (file == null || !file.isFile() || file.length() <= 0 || file.length() > 128 * 1024) return null;
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream((int) file.length())) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > 128 * 1024) return null;
                out.write(buffer, 0, count);
            }
            JSONObject value = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            return value.optInt("schemaVersion", -1) == 1 && value.optJSONArray("sources") != null ? value : null;
        } catch (Exception ignored) { return null; }
    }

    private static void refreshHealth(Context app) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(HEALTH_URL).openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return;
            if (connection.getContentLength() > 128 * 1024) return;
            JSONObject value;
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096]; int count;
                while ((count = connection.getInputStream().read(buffer)) != -1) {
                    if (out.size() + count > 128 * 1024) return;
                    out.write(buffer, 0, count);
                }
                value = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
            if (value.optInt("schemaVersion", -1) != 1 || value.optJSONArray("sources") == null) return;
            File target = healthCacheFile(app);
            if (target == null) return;
            File temp = new File(target.getParentFile(), HEALTH_FILE_NAME + ".tmp");
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(value.toString().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            if (!temp.renameTo(target)) temp.delete();
        } catch (Exception ignored) {
            // Keep the last valid health report. Stale reports fail closed during filtering.
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static void refresh(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            JSONObject result = null;
            boolean network = false;
            String message = "使用本地音乐配置";
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(CONFIG_URL).openConnection();
                connection.setConnectTimeout(7000);
                connection.setReadTimeout(7000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("User-Agent", "MantingDrama-AndroidTV/1.0");
                String etag = prefs(app).getString("etag", "");
                String modified = prefs(app).getString("last_modified", "");
                if (!etag.isEmpty()) connection.setRequestProperty("If-None-Match", etag);
                if (!modified.isEmpty()) connection.setRequestProperty("If-Modified-Since", modified);
                int status = connection.getResponseCode();
                if (status == HttpURLConnection.HTTP_NOT_MODIFIED) {
                    result = loadCached(app);
                    if (result == null) throw new IllegalStateException("服务器返回304，但本地缓存不可用");
                    prefs(app).edit().putLong("saved_at", System.currentTimeMillis()).apply();
                    network = true;
                    message = "音乐配置已是最新";
                } else if (status == HttpURLConnection.HTTP_OK) {
                    String type = connection.getContentType();
                    if (type != null && !type.toLowerCase().contains("json") && !type.toLowerCase().contains("text/plain"))
                        throw new IllegalStateException("配置服务器返回了非 JSON 内容");
                    int declared = connection.getContentLength();
                    if (declared > MAX_BYTES) throw new IllegalStateException("音乐配置超过大小限制");
                    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = connection.getInputStream().read(buffer)) != -1) {
                            if (out.size() + count > MAX_BYTES) throw new IllegalStateException("音乐配置超过大小限制");
                            out.write(buffer, 0, count);
                        }
                        JSONObject parsed = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
                        if (!validate(parsed)) throw new IllegalStateException("音乐配置未通过安全校验");
                        File target = cacheFile(app);
                        if (target == null) throw new IllegalStateException("无法创建音乐配置缓存");
                        File temp = new File(target.getParentFile(), FILE_NAME + ".tmp");
                        try (FileOutputStream fileOut = new FileOutputStream(temp)) {
                            fileOut.write(out.toByteArray());
                            fileOut.getFD().sync();
                        }
                        if (!temp.renameTo(target)) {
                            temp.delete();
                            throw new IllegalStateException("无法保存音乐配置");
                        }
                        prefs(app).edit()
                            .putString("etag", connection.getHeaderField("ETag") == null ? "" : connection.getHeaderField("ETag"))
                            .putString("last_modified", connection.getHeaderField("Last-Modified") == null ? "" : connection.getHeaderField("Last-Modified"))
                            .putLong("saved_at", System.currentTimeMillis()).apply();
                        result = parsed;
                        network = true;
                        message = "音乐配置更新成功";
                    }
                } else {
                    throw new IllegalStateException("配置服务器 HTTP " + status);
                }
            } catch (Exception error) {
                result = loadCached(app);
                message = result == null ? "暂时无法连接音乐配置中心" : "网络暂不可用，已使用上次有效配置";
            } finally {
                if (connection != null) connection.disconnect();
            }
            refreshHealth(app);
            final JSONObject delivered = result;
            final boolean fromNetwork = network;
            final String note = message;
            MAIN.post(() -> callback.onComplete(delivered, fromNetwork, note));
        });
    }

    private static boolean validate(JSONObject root) {
        if (root == null || root.optInt("schemaVersion", -1) != 1) return false;
        JSONArray sources = root.optJSONArray("sources");
        JSONArray tracks = root.optJSONArray("tracks");
        if (sources == null || sources.length() > 100 || (tracks != null && tracks.length() > 1000)) return false;
        java.util.HashMap<String, JSONObject> approved = new java.util.HashMap<>();
        for (int i = 0; i < sources.length(); i++) {
            JSONObject source = sources.optJSONObject(i);
            if (source == null) return false;
            String id = source.optString("id", "");
            if (id.isEmpty() || source.optString("region", "").isEmpty()
                || source.optString("regionCode", "").isEmpty()
                || !isHttps(source.optString("evidenceUrl", ""))) return false;
            if (source.optBoolean("offlineCachingAllowed", false)
                && (!"verified".equals(source.optString("licenseStatus", ""))
                    || !source.optBoolean("inAppPlaybackAllowed", false))) return false;
            boolean allowed = source.optBoolean("enabled", false)
                && "free".equals(source.optString("freeStatus", ""))
                && !source.optBoolean("membershipRequired", true)
                && "verified".equals(source.optString("licenseStatus", ""))
                && source.optBoolean("inAppPlaybackAllowed", false)
                && isHttps(source.optString("homepage", ""));
            if (allowed) approved.put(id, source);
        }
        if (tracks == null) return true;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track == null) return false;
            String sourceId = track.optString("sourceId", "");
            String stream = track.optString("streamUrl", "");
            if (track.optString("id", "").isEmpty() || track.optString("title", "").isEmpty()
                || track.optString("license", "").isEmpty()) return false;
            if (!isHttps(stream) || !isHttps(track.optString("licenseUrl", ""))
                || !isHttps(track.optString("evidenceUrl", ""))) return false;
            if (!approved.containsKey(sourceId)) return false;
            if (!track.optBoolean("freeVerified", false)
                || !track.optBoolean("licenseVerified", false)
                || !track.optBoolean("inAppPlaybackAllowed", false)
                || track.optBoolean("membershipRequired", true)) return false;
            if (track.optBoolean("offlineCachingAllowed", false)
                && !approved.get(sourceId).optBoolean("offlineCachingAllowed", false)) return false;
        }
        return true;
    }

    private static boolean isHttps(String value) {
        return value != null && value.startsWith("https://") && value.length() <= 2048;
    }

    public static ArrayList<JSONObject> approvedTracks(Context context, JSONObject config) {
        ArrayList<JSONObject> result = new ArrayList<>();
        if (config == null || !validate(config)) return result;
        JSONObject health = loadHealth(context);
        if (health == null) return result;
        long checkedAt = parseIsoTime(health.optString("checkedAt", ""));
        if (checkedAt <= 0 || System.currentTimeMillis() - checkedAt > 48L * 60L * 60L * 1000L) return result;
        java.util.HashMap<String, String> healthBySource = new java.util.HashMap<>();
        JSONArray healthSources = health.optJSONArray("sources");
        for (int h = 0; h < healthSources.length(); h++) {
            JSONObject item = healthSources.optJSONObject(h);
            if (item != null) healthBySource.put(item.optString("id", ""), item.optString("status", ""));
        }
        JSONArray tracks = config.optJSONArray("tracks");
        if (tracks == null) return result;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track != null && "healthy".equals(healthBySource.get(track.optString("sourceId", "")))) result.add(track);
        }
        return result;
    }


    private static long parseIsoTime(String value) {
        try {
            java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US);
            return format.parse(value).getTime();
        } catch (Exception ignored) { return 0L; }
    }


    public static String healthSummary(Context context) {
        JSONObject health = loadHealth(context);
        if (health == null || "not_configured".equals(health.optString("status", ""))) {
            return "每日健康检查：尚无已核验来源";
        }
        long checked = parseIsoTime(health.optString("checkedAt", ""));
        if (checked <= 0 || System.currentTimeMillis() - checked > 48L * 60L * 60L * 1000L) {
            return "每日健康检查：报告已过期，相关歌曲已隐藏";
        }
        int healthy = 0;
        int unhealthy = 0;
        JSONArray sources = health.optJSONArray("sources");
        if (sources != null) {
            for (int i=0;i<sources.length();i++) {
                JSONObject source = sources.optJSONObject(i);
                if (source == null) continue;
                if ("healthy".equals(source.optString("status", ""))) healthy++;
                else if ("unhealthy".equals(source.optString("status", ""))) unhealthy++;
            }
        }
        return "每日健康检查：" + healthy + " 个来源可达，" + unhealthy + " 个来源异常（仅为CI网络探测）";
    }

    public static JSONObject sourceForTrack(JSONObject config, JSONObject track) {
        if (config == null || track == null) return null;
        JSONArray sources = config.optJSONArray("sources");
        if (sources == null) return null;
        String id = track.optString("sourceId", "");
        for (int i = 0; i < sources.length(); i++) {
            JSONObject source = sources.optJSONObject(i);
            if (source != null && id.equals(source.optString("id", ""))) return source;
        }
        return null;
    }

    public static long lastUpdated(Context c) { return prefs(c).getLong("saved_at", 0L); }
}
