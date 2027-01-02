package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Daily, free-only music-source HTTP reachability check. HTTP reachability is not playback verification and never adds or exposes songs. */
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
    OkHttpClient client = ProxySettings.createClient(context);
    String raw = fetchCatalog(client);
    if (raw == null || raw.isEmpty()) raw = prefs.getString(CACHE_KEY, "");
    if (raw == null || raw.isEmpty()) {
      prefs.edit().putString("music_health_status", "catalog_unavailable").apply();
      return Result.retry();
    }

    int checked = 0, reachable = 0, failed = 0;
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
          if (probe(client, url)) reachable++; else failed++;
        }
      }
    } catch (Exception e) {
      prefs.edit().putString("music_health_status", "catalog_invalid").apply();
      return Result.retry();
    }

    String state = checked == 0 ? "no_verified_sources" : (failed == 0 ? "http_reachable_playback_unverified" : "some_sources_unreachable_playback_unverified");
    prefs.edit()
      .putLong("music_health_last_check", System.currentTimeMillis())
      .putInt("music_health_checked_count", checked)
      .putInt("music_health_available_count", reachable)
      .putInt("music_health_http_reachable_count", reachable)
      .putInt("music_health_playback_verified_count", 0)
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

  /** Checks only that an HTTPS response begins; this is not an audio decode/playback test. */
  private boolean probe(OkHttpClient client, String address) {
    Request request = new Request.Builder().url(address)
      .header("Range", "bytes=0-0")
      .header("User-Agent", "MantingDrama/2.5")
      .get().build();
    try (Response response = client.newCall(request).execute()) {
      if (response.code() != 200 && response.code() != 206) return false;
      ResponseBody body = response.body();
      if (body == null) return false;
      try (InputStream in = body.byteStream()) { return in.read() >= 0; }
    } catch (Exception ignored) {
      return false;
    }
  }

  private String fetchCatalog(OkHttpClient client) {
    Request request = new Request.Builder().url(CATALOG_URL)
      .header("Cache-Control", "no-cache")
      .header("User-Agent", "MantingDrama/2.5")
      .get().build();
    try (Response response = client.newCall(request).execute()) {
      if (!response.isSuccessful() || response.body() == null) return null;
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      try (InputStream in = response.body().byteStream()) {
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) {
          if (out.size() + count > MAX_CATALOG_CHARS) return null;
          out.write(buffer, 0, count);
        }
      }
      String raw = out.toString("UTF-8");
      new JSONObject(raw);
      getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putString(CACHE_KEY, raw).apply();
      return raw;
    } catch (Exception ignored) {
      return null;
    }
  }
}
