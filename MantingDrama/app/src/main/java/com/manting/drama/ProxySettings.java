package com.manting.drama;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.Executor;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import okhttp3.Credentials;
import okhttp3.OkHttpClient;

/** Local-only proxy settings. Credentials are encrypted with an Android Keystore AES-GCM key. */
public final class ProxySettings {
  private static final String PREFS = "manting_settings";
  private static final String HOST = "proxy_host";
  private static final String PORT = "proxy_port";
  private static final String TYPE = "proxy_type";
  private static final String CREDENTIALS = "proxy_credentials_enc";
  private static final String KEY_ALIAS = "manting.proxy.credentials.v1";

  private ProxySettings() {}

  private static SharedPreferences prefs(Context context) {
    return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  public static boolean isEnabled(Context context) {
    String host = prefs(context).getString(HOST, "");
    int port = prefs(context).getInt(PORT, 0);
    return validHost(host) && port > 0 && port <= 65535;
  }

  public static boolean validHost(String host) {
    return host != null && host.matches("[A-Za-z0-9.-]{1,253}") && !host.startsWith(".") && !host.endsWith(".");
  }

  public static String host(Context context) { return prefs(context).getString(HOST, ""); }
  public static int port(Context context) { return prefs(context).getInt(PORT, 0); }
  public static String type(Context context) { return prefs(context).getString(TYPE, "HTTP"); }

  public static String[] credentials(Context context) {
    String encrypted = prefs(context).getString(CREDENTIALS, "");
    if (encrypted.isEmpty()) return new String[]{"", ""};
    try {
      String decoded = decrypt(encrypted);
      int split = decoded.indexOf('\n');
      if (split < 0) return new String[]{"", ""};
      return new String[]{decoded.substring(0, split), decoded.substring(split + 1)};
    } catch (Exception e) {
      return new String[]{"", ""};
    }
  }

  public static void save(Context context, String host, int port, String type, String username, String password) throws Exception {
    if (!validHost(host) || port < 1 || port > 65535) throw new IllegalArgumentException("代理主机或端口无效");
    boolean socks = "SOCKS5".equals(type);
    if (socks && username != null && !username.isEmpty()) throw new IllegalArgumentException("当前 SOCKS5 模式仅支持无认证代理");
    String encrypted = "";
    if (username != null && !username.isEmpty()) encrypted = encrypt(username + "\n" + (password == null ? "" : password));
    prefs(context).edit()
      .putString(HOST, host)
      .putInt(PORT, port)
      .putString(TYPE, socks ? "SOCKS5" : "HTTP")
      .putString(CREDENTIALS, encrypted)
      .apply();
  }

  public static void clear(Context context) {
    prefs(context).edit().remove(HOST).remove(PORT).remove(TYPE).remove(CREDENTIALS).apply();
    try {
      KeyStore store = KeyStore.getInstance("AndroidKeyStore");
      store.load(null);
      if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS);
    } catch (Exception ignored) {}
  }

  public static OkHttpClient createClient(Context context) {
    String host = host(context);
    int port = port(context);
    if (!isEnabled(context)) return new OkHttpClient.Builder().followSslRedirects(false).build();
    String[] auth = credentials(context);
    return createClient(host, port, type(context), auth[0], auth[1]);
  }

  public static OkHttpClient createClient(String host, int port, String type, String username, String password) {
    OkHttpClient.Builder builder = new OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(false)
      .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
      .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
      .callTimeout(25, java.util.concurrent.TimeUnit.SECONDS);
    if (!validHost(host) || port < 1 || port > 65535) return builder.build();
    Proxy.Type proxyType = "SOCKS5".equals(type) ? Proxy.Type.SOCKS : Proxy.Type.HTTP;
    builder.proxy(new Proxy(proxyType, new InetSocketAddress(host, port)));
    if (proxyType == Proxy.Type.HTTP && username != null && !username.isEmpty()) {
      final String credential = Credentials.basic(username, password == null ? "" : password, StandardCharsets.UTF_8);
      builder.proxyAuthenticator((route, response) -> {
        if (response.request().header("Proxy-Authorization") != null) return null;
        return response.request().newBuilder().header("Proxy-Authorization", credential).build();
      });
    }
    return builder.build();
  }

  /** WebView proxy override is process-wide and only supports unauthenticated HTTP proxies here. */
  public static boolean applyWebViewProxy(Context context, Executor executor, Runnable completion) {
    try {
      if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE) || !isEnabled(context) || !"HTTP".equals(type(context))) return false;
      String[] auth = credentials(context);
      if (auth[0] != null && !auth[0].isEmpty()) return false;
      ProxyConfig config = new ProxyConfig.Builder().addProxyRule(host(context) + ":" + port(context)).build();
      ProxyController.getInstance().setProxyOverride(config, executor, completion);
      return true;
    } catch (Exception ignored) {
      return false;
    }
  }

  public static void clearWebViewProxy(Executor executor) {
    try {
      if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE))
        ProxyController.getInstance().clearProxyOverride(executor, () -> {});
    } catch (Exception ignored) {}
  }

  private static SecretKey getKey() throws Exception {
    KeyStore store = KeyStore.getInstance("AndroidKeyStore");
    store.load(null);
    if (!store.containsAlias(KEY_ALIAS)) {
      KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
      KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true)
        .build();
      generator.init(spec);
      generator.generateKey();
    }
    return (SecretKey) store.getKey(KEY_ALIAS, null);
  }

  private static String encrypt(String value) throws Exception {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, getKey());
    byte[] iv = cipher.getIV();
    byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
    ByteBuffer buffer = ByteBuffer.allocate(1 + iv.length + encrypted.length);
    buffer.put((byte) iv.length);
    buffer.put(iv);
    buffer.put(encrypted);
    return Base64.encodeToString(buffer.array(), Base64.NO_WRAP);
  }

  private static String decrypt(String value) throws Exception {
    byte[] raw = Base64.decode(value, Base64.NO_WRAP);
    ByteBuffer buffer = ByteBuffer.wrap(raw);
    int ivLength = buffer.get() & 0xff;
    if (ivLength < 12 || ivLength > 16 || buffer.remaining() <= ivLength) throw new IllegalArgumentException("invalid encrypted proxy credentials");
    byte[] iv = new byte[ivLength];
    buffer.get(iv);
    byte[] encrypted = new byte[buffer.remaining()];
    buffer.get(encrypted);
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, iv));
    return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
  }
}
