package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Small, bounded, app-private cache for reusable catalogue metadata. */
public final class CatalogCacheStore {
    private static final String PREFS = "manting_catalog_cache";
    private static final String FILE_NAME = "catalog-v1.json";
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private CatalogCacheStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static File cacheFile(Context context) {
        File dir = new File(context.getApplicationContext().getFilesDir(), "catalog-cache");
        if (!dir.exists() && !dir.mkdirs()) return null;
        return new File(dir, FILE_NAME);
    }

    public static String load(Context context) {
        File file = cacheFile(context);
        if (file == null || !file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) return "";
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream((int) file.length())) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > MAX_BYTES) return "";
                out.write(buffer, 0, count);
            }
            String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
            new JSONObject(json);
            return json;
        } catch (Exception ignored) {
            return "";
        }
    }

    public static boolean save(Context context, String json, String etag, String lastModified) {
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) return false;
        try {
            new JSONObject(json);
            File target = cacheFile(context);
            if (target == null) return false;
            File temp = new File(target.getParentFile(), FILE_NAME + ".tmp");
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(bytes);
                out.getFD().sync();
            }
            // Rename over the previous file so a failed write does not erase the last good cache.
            if (!temp.renameTo(target)) {
                temp.delete();
                return false;
            }
            prefs(context).edit()
                    .putString("etag", etag == null ? "" : etag)
                    .putString("last_modified", lastModified == null ? "" : lastModified)
                    .putLong("saved_at", System.currentTimeMillis())
                    .apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static String etag(Context context) { return prefs(context).getString("etag", ""); }
    public static String lastModified(Context context) { return prefs(context).getString("last_modified", ""); }
    public static long savedAt(Context context) { return prefs(context).getLong("saved_at", 0L); }

    public static boolean isFresh(Context context, long maxAgeMillis) {
        long saved = savedAt(context);
        File file = cacheFile(context);
        return saved > 0 && System.currentTimeMillis() - saved >= 0
                && System.currentTimeMillis() - saved < maxAgeMillis
                && file != null && file.isFile() && file.length() > 0 && file.length() <= MAX_BYTES;
    }

    public static void touch(Context context) {
        prefs(context).edit().putLong("saved_at", System.currentTimeMillis()).apply();
    }
}
