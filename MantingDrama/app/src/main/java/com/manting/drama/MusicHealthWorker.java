package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** Daily, free-only music-source health check. It never adds or exposes unverified songs. */
public class MusicHealthWorker extends Worker {
  private static final String PREFS = "manting_settings";
  private static final String CACHE_KEY = "catalog_json";
  private static final String CATALOG_URL = "https://raw.githubusercontent.com/Telegram-haha/MyDouyin/manting-hk-drama/MantingDrama/catalog/catalog.json";
  private static final int MAX_CATALOG_CHARS = 5 * 1024 * 1024;

  public MusicHealthWorker(@NonNull Context context, @NonNull WorkerParameters params) {
    super(context, params);
  }

  @NonNull @Override public Result doWork() {
    Context context = getApplicationContext();
    SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    String raw = fetchCatalog();
    if (raw == null || raw.isEmpty()) raw = prefs.getString(CACHE_KEY, "");
    if (raw == null || raw.isEmpty()) {
      prefs.edit().putString("music_health_status", "catalog_unavailable").apply();
      return Result.retry();
    }

    int checked = 0, healthy = 0, failed = 0;
    try {
      JSONObject root = new JSONObject(raw);
      JSONArray items = root.optJSONArray("items");
      if (items != null) {
        for (int i = 0; i < items.length(); i++) {
          JSONObject item = items.optJSONObject(i);
          if (item == null || !isVerifiedFreeMusic(item)) continue;
          String url = item.optString("url", "");
          if (!url.startsWith("https://")) continue;
          checked++;
          if (probe(url)) healthy++; else failed++;
        }
      }
    } catch (Exception e) {
      prefs.edit().putString("music_health_status", "catalog_invalid").apply();
      return Result.retry();
    }

    String state = checked == 0 ? "no_verified_sources" : (failed == 0 ? "healthy" : "some_sources_unavailable");
    prefs.edit()
      .putLong("music_health_last_check", System.currentTimeMillis())
      .putInt("music_health_checked_count", checked)
      .putInt("music_health_available_count", healthy)
      .putInt("music_health_failed_count", failed)
      .putString("music_health_status", state)
      .apply();
    return Result.success();
  }

  private boolean isVerifiedFreeMusic(JSONObject item) {
    String category = item.optString("category", "");
    String sourceType = item.optString("sourceType", "stream");
    return ("音乐".equals(category) || "music".equalsIgnoreCase(category))
      && !"official_portal".equals(sourceType)
      && item.optBoolean("freeVerified", false)
      && item.optBoolean("licenseVerified", false)
      && item.optBoolean("playableVerified", false);
  }

  private boolean probe(String address) {
    HttpURLConnection connection = null;
    try {
      connection = (HttpURLConnection) new URL(address).openConnection();
      connection.setRequestMethod("GET");
      connection.setConnectTimeout(8000);
      connection.setReadTimeout(8000);
      connection.setInstanceFollowRedirects(false);
      connection.setRequestProperty("Range", "bytes=0-0");
      connection.setRequestProperty("User-Agent", "MantingDrama/2.5");
      int code = connection.getResponseCode();
      if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) return false;
      try (InputStream in = connection.getInputStream()) {
        return in.read() >= 0;
      }
    } catch (Exception ignored) {
      return false;
    } finally {
      if (connection != null) connection.disconnect();
    }
  }

  private String fetchCatalog() {
    HttpURLConnection connection = null;
    try {
      connection = (HttpURLConnection) new URL(CATALOG_URL).openConnection();
      connection.setRequestMethod("GET");
      connection.setConnectTimeout(9000);
      connection.setReadTimeout(9000);
      connection.setInstanceFollowRedirects(false);
      connection.setRequestProperty("Cache-Control", "no-cache");
      connection.setRequestProperty("User-Agent", "MantingDrama/2.5");
      int code = connection.getResponseCode();
      if (code < 200 || code >= 300) return null;
      StringBuilder out = new StringBuilder();
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
        String line;
        while ((line = reader.readLine()) != null) {
          out.append(line);
          if (out.length() > MAX_CATALOG_CHARS) return null;
        }
      }
      String raw = out.toString();
      new JSONObject(raw);
      getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putString(CACHE_KEY, raw).apply();
      return raw;
    } catch (Exception ignored) {
      return null;
    } finally {
      if (connection != null) connection.disconnect();
    }
  }
}
