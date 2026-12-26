package com.manting.drama;

import android.content.Context;
import android.os.StatFs;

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
import java.util.Collections;
import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small, permission-gated offline music store with a strict disk budget for low-memory TVs. */
public final class MusicOfflineStore {
    private static final long MAX_TRACK_BYTES = 25L * 1024L * 1024L;
    private static final long MAX_TOTAL_BYTES = 80L * 1024L * 1024L;
    private static final long MIN_FREE_BYTES = 220L * 1024L * 1024L;
    private static final long MAX_IDLE_AGE_MS = 30L * 24L * 60L * 60L * 1000L;
    private static final String INDEX = "index-v1.json";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    public interface Callback { void onComplete(boolean ok, String message, String localPath); }
    private MusicOfflineStore() { }

    private static File directory(Context context) {
        File dir = new File(context.getApplicationContext().getFilesDir(), "music-offline");
        if (!dir.exists() && !dir.mkdirs()) return null;
        return dir;
    }

    private static File indexFile(Context context) {
        File dir = directory(context);
        return dir == null ? null : new File(dir, INDEX);
    }

    private static synchronized JSONObject readIndex(Context context) {
        File file = indexFile(context);
        if (file == null || !file.isFile() || file.length() > 256 * 1024) return new JSONObject();
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            JSONObject value = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            return value.optInt("schemaVersion", -1) == 1 ? value : new JSONObject();
        } catch (Exception ignored) { return new JSONObject(); }
    }

    private static synchronized boolean writeIndex(Context context, JSONObject index) {
        File file = indexFile(context);
        if (file == null) return false;
        File temp = new File(file.getParentFile(), INDEX + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(index.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (Exception error) { temp.delete(); return false; }
        if (temp.renameTo(file)) return true;
        temp.delete(); return false;
    }

    private static String safeId(String id) {
        if (id == null || !id.matches("[A-Za-z0-9._-]{1,100}")) return null;
        return id;
    }

    private static boolean hasOfflinePermission(JSONObject track, JSONObject source) {
        return track != null && source != null
            && track.optBoolean("offlineCachingAllowed", false)
            && source.optBoolean("enabled", false)
            && source.optBoolean("inAppPlaybackAllowed", false)
            && source.optBoolean("offlineCachingAllowed", false)
            && track.optBoolean("freeVerified", false)
            && track.optBoolean("licenseVerified", false)
            && track.optBoolean("inAppPlaybackAllowed", false)
            && !track.optBoolean("membershipRequired", true)
            && "verified".equals(source.optString("licenseStatus", ""))
            && "free".equals(source.optString("freeStatus", ""))
            && !source.optBoolean("membershipRequired", true);
    }

    public static String savedPath(Context context, String trackId) {
        String id = safeId(trackId);
        if (id == null) return null;
        File dir = directory(context);
        if (dir == null) return null;
        JSONObject record = readIndex(context).optJSONObject(id);
        if (record == null || !record.optBoolean("offlineCachingAllowed", false)) return null;
        File audio = new File(dir, id + ".audio");
        if (!audio.isFile() || audio.length() <= 0 || audio.length() > MAX_TRACK_BYTES) return null;
        return audio.getAbsolutePath();
    }

    public static void markPlayed(Context context, String trackId) {
        String id = safeId(trackId);
        if (id == null) return;
        JSONObject index = readIndex(context);
        JSONObject record = index.optJSONObject(id);
        if (record == null) return;
        try {
            record.put("lastPlayedAt", System.currentTimeMillis());
            index.put(id, record);
            writeIndex(context, index);
        } catch (Exception ignored) { }
    }

    public static void save(Context context, JSONObject track, JSONObject source, Callback callback) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            String message = "无法离线保存";
            String path = null;
            boolean ok = false;
            String id = track == null ? null : safeId(track.optString("id", ""));
            if (id == null || !hasOfflinePermission(track, source)) {
                message = "该曲目或来源未明确允许离线保存，已禁止下载";
            } else {
                File dir = directory(app);
                File target = dir == null ? null : new File(dir, id + ".audio");
                File temp = dir == null ? null : new File(dir, id + ".tmp");
                try {
                    if (dir == null || target == null || temp == null) throw new IllegalStateException("无法创建离线目录");
                    cleanup(app, false);
                    StatFs stat = new StatFs(app.getFilesDir().getAbsolutePath());
                    if (stat.getAvailableBytes() < MIN_FREE_BYTES + MAX_TRACK_BYTES) throw new IllegalStateException("设备剩余空间不足，需预留系统空间和单曲下载空间");
                    HttpURLConnection connection = (HttpURLConnection) new URL(track.optString("streamUrl", "")).openConnection();
                    connection.setConnectTimeout(8000);
                    connection.setReadTimeout(12000);
                    connection.setInstanceFollowRedirects(true);
                    connection.setRequestProperty("User-Agent", "MantingDrama-AndroidTV/1.0");
                    int status = connection.getResponseCode();
                    if (status != HttpURLConnection.HTTP_OK) throw new IllegalStateException("音乐源 HTTP " + status);
                    URL finalUrl = connection.getURL();
                    if (!"https".equalsIgnoreCase(finalUrl.getProtocol())) throw new IllegalStateException("下载跳转到非 HTTPS 地址");
                    int declared = connection.getContentLength();
                    if (declared > MAX_TRACK_BYTES) throw new IllegalStateException("单曲超过离线保存大小限制（25MB）");
                    String type = connection.getContentType();
                    if (type != null && !(type.toLowerCase().startsWith("audio/") || type.toLowerCase().contains("octet-stream"))) {
                        throw new IllegalStateException("来源返回的不是音频文件");
                    }
                    long total = 0;
                    try (java.io.InputStream in = connection.getInputStream();
                         FileOutputStream out = new FileOutputStream(temp)) {
                        byte[] buffer = new byte[8192]; int count;
                        while ((count = in.read(buffer)) != -1) {
                            total += count;
                            if (total > MAX_TRACK_BYTES) throw new IllegalStateException("单曲超过离线保存大小限制（25MB）");
                            out.write(buffer, 0, count);
                        }
                        out.getFD().sync();
                    } finally { connection.disconnect(); }
                    if (total <= 0) throw new IllegalStateException("下载内容为空");
                    if (target.exists() && !target.delete()) throw new IllegalStateException("无法替换旧缓存");
                    if (!temp.renameTo(target)) throw new IllegalStateException("保存离线文件失败");
                    JSONObject index = readIndex(app);
                    JSONObject record = new JSONObject();
                    record.put("title", track.optString("title", ""));
                    record.put("artist", track.optString("artist", ""));
                    record.put("sourceId", track.optString("sourceId", ""));
                    record.put("offlineCachingAllowed", true);
                    record.put("bytes", total);
                    record.put("savedAt", System.currentTimeMillis());
                    record.put("lastPlayedAt", System.currentTimeMillis());
                    index.put(id, record);
                    if (!writeIndex(app, index)) throw new IllegalStateException("离线索引保存失败");
                    cleanup(app, true);
                    path = target.getAbsolutePath();
                    ok = true;
                    message = "离线保存完成";
                } catch (Exception error) {
                    if (temp != null) temp.delete();
                    message = error.getMessage() == null ? "离线保存失败" : error.getMessage();
                }
            }
            final boolean result = ok; final String note = message; final String local = path;
            if (callback != null) {\n                new android.os.Handler(app.getMainLooper()).post(() -> callback.onComplete(result, note, local));\n            }
        });
    }

    /** Removes least-recently-used files when cache budget or free-space reserve is crossed. */
    public static void cleanup(Context context, boolean enforceBudget) {
        Context app = context.getApplicationContext();
        File dir = directory(app);
        if (dir == null) return;
        JSONObject index = readIndex(app);
        java.util.Iterator<String> keys = index.keys();
        ArrayList<String> removeIds = new ArrayList<>();
        long total = 0;
        ArrayList<JSONObject> entries = new ArrayList<>();
        while (keys.hasNext()) {
            String id = keys.next();
            JSONObject record = index.optJSONObject(id);
            File file = new File(dir, id + ".audio");
            if (record == null || !record.optBoolean("offlineCachingAllowed", false) || !file.isFile()) {
                if (file.exists()) file.delete();
                removeIds.add(id);
                continue;
            }
            total += file.length();
            JSONObject entry = new JSONObject();
            try {
                entry.put("id", id);
                entry.put("lastPlayedAt", record.optLong("lastPlayedAt", record.optLong("savedAt", 0)));
                entry.put("bytes", file.length());
            } catch (Exception ignored) { }
            entries.add(entry);
        }
        for (String id : removeIds) index.remove(id);
        long now = System.currentTimeMillis();
        boolean removedIdle = false;
        ArrayList<JSONObject> retained = new ArrayList<>();
        for (JSONObject entry : entries) {
            if (now - entry.optLong("lastPlayedAt", now) > MAX_IDLE_AGE_MS) {
                String id = entry.optString("id", "");
                File file = new File(dir, id + ".audio");
                long bytes = file.length();
                if (file.delete()) total -= bytes;
                index.remove(id);
                removedIdle = true;
            } else {
                retained.add(entry);
            }
        }
        entries = retained;
        // Remove abandoned temporary downloads and unindexed audio files.
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                String name = file.getName();
                if (name.endsWith(".tmp") && now - file.lastModified() > 24L * 60L * 60L * 1000L) file.delete();
                else if (name.endsWith(".audio")) {
                    String id = name.substring(0, name.length() - ".audio".length());
                    if (!index.has(id)) file.delete();
                }
            }
        }
        StatFs stat = new StatFs(app.getFilesDir().getAbsolutePath());
        boolean lowSpace = stat.getAvailableBytes() < MIN_FREE_BYTES;
        if (!enforceBudget && !lowSpace && total <= MAX_TOTAL_BYTES) {
            if (!removeIds.isEmpty() || removedIdle) writeIndex(app, index);
            return;
        }
        Collections.sort(entries, (left, right) -> Long.compare(left.optLong("lastPlayedAt", 0), right.optLong("lastPlayedAt", 0)));
        for (JSONObject entry : entries) {
            stat = new StatFs(app.getFilesDir().getAbsolutePath());
            if (total <= MAX_TOTAL_BYTES && stat.getAvailableBytes() >= MIN_FREE_BYTES) break;
            String id = entry.optString("id", "");
            File file = new File(dir, id + ".audio");
            long bytes = file.length();
            if (file.delete()) total -= bytes;
            index.remove(id);
        }
        writeIndex(app, index);
    }

    public static void purgeUnauthorized(Context context, JSONObject config) {
        Context app = context.getApplicationContext();
        JSONObject index = readIndex(app);
        File dir = directory(app);
        if (dir == null) return;
        java.util.Iterator<String> keys = index.keys();
        ArrayList<String> removeIds = new ArrayList<>();
        while (keys.hasNext()) {
            String id = keys.next();
            JSONObject track = findTrack(config, id);
            JSONObject source = track == null ? null : findSource(config, track.optString("sourceId", ""));
            if (track == null || !hasOfflinePermission(track, source)) {
                new File(dir, id + ".audio").delete();
                removeIds.add(id);
            }
        }
        for (String id : removeIds) index.remove(id);
        writeIndex(app, index);
    }

    private static JSONObject findTrack(JSONObject config, String id) {
        if (config == null) return null;
        JSONArray tracks = config.optJSONArray("tracks");
        if (tracks == null) return null;
        for (int i=0;i<tracks.length();i++) {
            JSONObject item = tracks.optJSONObject(i);
            if (item != null && id.equals(item.optString("id", ""))) return item;
        }
        return null;
    }

    private static JSONObject findSource(JSONObject config, String id) {
        if (config == null) return null;
        JSONArray sources = config.optJSONArray("sources");
        if (sources == null) return null;
        for (int i=0;i<sources.length();i++) {
            JSONObject item = sources.optJSONObject(i);
            if (item != null && id.equals(item.optString("id", ""))) return item;
        }
        return null;
    }
}
