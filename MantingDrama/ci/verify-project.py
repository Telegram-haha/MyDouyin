#!/usr/bin/env python3
"""Offline integrity checks for the Manting Drama Android TV project."""
import base64
from datetime import datetime
import json
import re
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
catalog_path = root / "catalog" / "catalog.json"
java_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "MainActivity.java"
asset_path = root / "app" / "src" / "main" / "assets" / "moon_launcher.jpg.b64"
manifest_path = root / "app" / "src" / "main" / "AndroidManifest.xml"
portal_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "PortalActivity.java"
gradle_path = root / "app" / "build.gradle"
root_gradle_path = root / "build.gradle"
workflow_path = root.parent / ".github" / "workflows" / "manting-drama.yml"
proxy_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "ProxySettings.java"
proxy_activity_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "ProxySubscriptionActivity.java"
player_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "PlayerActivity.java"
local_media_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "LocalMediaActivity.java"
music_worker_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "MusicHealthWorker.java"
wallpaper_drawable_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "MantingWallpaperDrawable.java"

def fail(message):
    print("FAIL:", message, file=sys.stderr)
    raise SystemExit(1)

try:
    data = json.loads(catalog_path.read_text(encoding="utf-8"))
except Exception as exc:
    fail(f"catalog JSON cannot be parsed: {exc}")

items = data.get("items")
if not isinstance(items, list):
    fail("catalog.items must be an array")

ids = []
for index, item in enumerate(items):
    if not isinstance(item, dict):
        fail(f"catalog item {index} is not an object")
    item_id = item.get("id")
    if not isinstance(item_id, str) or not item_id.strip():
        fail(f"catalog item {index} has no stable id")
    ids.append(item_id)
    url = item.get("url", "")
    if url and (not isinstance(url, str) or not url.startswith("https://")):
        fail(f"catalog item {item_id} contains a non-HTTPS URL")
    if item.get("sourceType") == "official_portal":
        if item.get("freeVerified") or item.get("licenseVerified") or item.get("playableVerified"):
            fail(f"official portal {item_id} must not be represented as a verified direct stream")
if len(ids) != len(set(ids)):
    fail("catalog contains duplicate item ids")

if not isinstance(data.get("categories"), list):
    fail("catalog.categories must be an array")

java = java_path.read_text(encoding="utf-8")
theme_components_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "MantingThemeComponents.java"
if not theme_components_path.is_file():
    fail("shared Manting theme component library is missing")
theme_components = theme_components_path.read_text(encoding="utf-8")
for required in ("DEFAULT_GLASS_ALPHA = 204", "DEFAULT_GLASS_BLUR = 20",
                 "glassSurface(Context context", "focusSurface(Context context",
                 "KEY_GLASS_ALPHA", "KEY_GLASS_BLUR"):
    if required not in theme_components:
        fail(f"shared theme component library is missing design token: {required}")
if "MantingThemeComponents.glassSurface(this, radius)" not in java or "MantingThemeComponents.focusSurface(this, selected, focused)" not in java:
    fail("home UI is not consuming the shared glass component library")
if "MantingThemeComponents.KEY_GLASS_BLUR" not in java or "背景模糊强度：" not in java:
    fail("independent glass blur control is missing")
wall_names = re.search(r"WALL_NAMES\s*=\s*\{([^}]+)\}", java)
if not wall_names:
    fail("cannot locate the approved built-in theme library")
names = re.findall(r'"([^"]+)"', wall_names.group(1))
expected_themes = ["月光淡紫"]
if names != expected_themes:
    fail("only the single user-approved 月光淡紫 theme may be selectable")
if 'THEME_KEY = "theme_style"' not in java or "themeIndex=0;" not in java:
    fail("the single 月光淡紫 theme must remain fixed across launches")
if "showThemePicker()" in java or "REQ_CUSTOM_WALLPAPER" in java or "自定义底层壁纸" in java:
    fail("removed multi-theme and custom-wallpaper upload controls must not return")
# Glass rendering is centralized in MantingThemeComponents. Validate the
# shared component implementation rather than requiring its code to live in
# MainActivity (which only consumes the shared API).
if ("MantingThemeComponents.glassSurface(this, radius)" not in java
        or "Color.argb(glassAlpha(context)" not in theme_components
        or "DEFAULT_GLASS_ALPHA = 204" not in theme_components):
    fail("configurable translucent glass foreground surfaces are required")
if "heroWallpaper" in java:
    fail("custom wallpaper must not replace the foreground hero/card layer")
colors = re.search(r"WALL_COLORS\s*=\s*\{(.*?)\n  \};", java, re.S)
if not colors:
    fail("cannot locate the single built-in lavender theme palette")
palette_count = len(re.findall(r"\{Color\.rgb\(", colors.group(1)))
if palette_count != 1:
    fail("the single lavender theme must have exactly one color palette")
for theme_name in expected_themes:
    if theme_name not in java:
        fail(f"theme metadata is missing: {theme_name}")

try:
    raw = base64.b64decode(asset_path.read_text(encoding="ascii").strip(), validate=True)
except Exception as exc:
    fail(f"embedded launcher wallpaper is not valid base64: {exc}")
if not raw.startswith(bytes.fromhex("FFD8FF")):
    fail("embedded launcher wallpaper is not a JPEG image")

heroine_asset_path = root / "app" / "src" / "main" / "res" / "drawable-nodpi" / "moon_heroine.webp"
heroine_assets_dir = root / "app" / "src" / "main" / "assets"
heroine_parts = sorted(heroine_assets_dir.glob("moon_heroine.webp.b64.part*"))
if not heroine_parts:
    fail("the approved high-resolution heroine wallpaper source parts are missing")
try:
    heroine_encoded = "".join(part.read_text(encoding="ascii").strip() for part in heroine_parts)
    heroine_bytes = base64.b64decode(heroine_encoded, validate=True)
except Exception as exc:
    fail(f"embedded high-resolution heroine wallpaper is not valid base64: {exc}")
if len(heroine_bytes) < 20000 or len(heroine_bytes) > 70000 or not heroine_bytes.startswith(b"RIFF") or heroine_bytes[8:12] != b"WEBP":
    fail("heroine source must decode to a valid high-resolution WEBP image between 20 KB and 70 KB")
if not heroine_asset_path.is_file():
    fail("the decoded heroine WEBP resource output is missing; decodeMoonHeroine must run before packaging")
if "getResources().getDrawable(R.drawable.moon_heroine)" not in java or "wallpaperWithScrim(" not in java:
    fail("the moonlit heroine artwork must be applied as a full-screen background layer")
if "buildHero(body)" in java:
    fail("the heroine artwork must not occupy a separate hero banner above the home shortcuts")
if "wifiStatusView" not in java or "clockStatusView" not in java or "作者：穆青" not in java:
    fail("home must retain the reference Wi-Fi/time status and author credit")
if "homeContent.setVisibility(home ? View.VISIBLE : View.GONE)" not in java:
    fail("the five home shortcuts and player panel must remain grouped as one home-only section")
if "librarySection.setVisibility(home ? View.GONE : View.VISIBLE)" not in java:
    fail("category results must be hidden on the home page and shown only after navigation")
if "buildOwnerPanel(body)" in java or "buildRecentSection(body)" in java:
    fail("empty owner announcements and recent-history blocks must not crowd the reference home layout")
if ("music.setBackground(glassSurface(20))" not in java
        or "trending.setBackground(glassSurface(20))" not in java):
    fail("the home music player and recommendations must each use the active theme's glass surface")
if "暂无专辑封面" not in java or "黑胶唱片" in java:
    fail("the empty music state must not fake album artwork with a vinyl icon")

wallpaper_drawable = wallpaper_drawable_path.read_text(encoding="utf-8")
# Preset wallpapers remain on the bottom background layer beneath the
# translucent home and settings surfaces. User-supplied image uploads are disabled.
if "applyBuiltInWallpaper()" not in java or "showWallpaperScenePicker()" not in java:
    fail("the built-in wallpaper library and restore-default flow are required")
if "takePersistableUriPermission" in java or "ACTION_OPEN_DOCUMENT" in java:
    fail("custom wallpaper file selection and persisted image permissions must remain disabled")
wallpaper_asset = root / "app" / "src" / "main" / "assets" / "moon_wallpapers.b64"
if not wallpaper_asset.exists() or not wallpaper_asset.read_text(encoding="utf-8").strip():
    print("WARN: original 20-photo wallpaper collage is not yet embedded; 20 offline vector scenes remain available.")
if "The product is permanently ad-free" not in java:
    fail("remote advertising must remain disabled")
if "cloudApiBase" in java or "reportAnalytics(" in java or "reportSearch(" in java:
    fail("catalogue fetch and user analytics must remain local to the pinned public catalogue")
for required in ("fetchHttpsText(", "ProxySettings.createClient(this)", "chooseEpisodeRoutes(", "setItems(episodes", "wallpaper_scene",
                "hot_recommendation_count", "loadPosterImage(", "applyBuiltInWallpaper()",
                "buildHomeShortcutSection(homeContent)", "buildMusicAndTrending(homeContent)", "buildCategorySection(LinearLayout body)", "LanControlServer", "showLanControlDialog()",
                "QRCodeWriter", "focusDrawable(", "showVodCategoryPicker()"):
    if required not in java:
        fail(f"app is missing required local-proxy, episode-selection, LAN-control, focus or wallpaper feature: {required}")
if "推荐位 " in java or "等待管理员配置" in java:
    fail("the home page must not show fake recommendation slots or administrator-waiting placeholders")
player_source = player_path.read_text(encoding="utf-8")
for required in ("sortRoutesByLocalReliability", "recordRouteResult(true)", "recordRouteResult(false)", "manting_route_health", "manting_playback_progress", "savePlaybackPosition", "clearPlaybackPosition", "setMediaItem(", "MediaItem.fromUri(routes.get(routeIndex))"):
    if required not in player_source:
        fail(f"local playback reliability tracking is missing: {required}")
if "setMediaItems(playlistItems, playlistStartIndex, resumePositionMs)" not in player_source:
    fail("local audio/video continuous playlist playback is missing")
if "/api/analytics" in java or "/api/search" in java:
    fail("device analytics and search terms must not be uploaded")
for required in ("parseXmltvTime(", "xmlAttribute(", "formatEpgRange(", "startMs", "stopMs", "正在播出：", "接下来："):
    if required not in java:
        fail(f"XMLTV EPG time parsing/current-next programme matching is missing: {required}")
if r'Pattern.compile("<programme\\b([^>]*)>' not in java or r'Pattern.compile("<programme\\\\b' in java:
    fail("XMLTV programme tag regex must use a Java word-boundary escape, not a literal backslash")
if r'Pattern.compile("(?:^|\\s)' not in java or r'Pattern.compile("(?:^|\\\\s)' in java:
    fail("XMLTV attribute parser must use Java whitespace escapes correctly")
if ".setLenient(false)" not in java:
    fail("XMLTV date parsing must reject invalid calendar dates")

# Exercise the same XMLTV tag/attribute/time cases expected from the Java parser.
sample_xml = ('<programme start="20261228183000 +0800" '
              'stop="20261228193000 +0800" channel="tvb.jade">'
              '<title>晚间新闻 &amp; 天气</title></programme>')
tag_match = re.search(r"<programme\b([^>]*)>(.*?)</programme>", sample_xml,
                      re.IGNORECASE | re.DOTALL)
if not tag_match:
    fail("XMLTV test fixture could not match programme element")
attrs = tag_match.group(1)
def sample_xml_attr(attribute):
    match = re.search(r"(?:^|\s)" + re.escape(attribute) +
                      r"\s*=\s*(?:\"([^\"]*)\"|'([^']*)')",
                      attrs, re.IGNORECASE)
    return (match.group(1) if match and match.group(1) is not None
            else match.group(2) if match else "")
start_text = sample_xml_attr("start")
stop_text = sample_xml_attr("stop")
channel_text = sample_xml_attr("channel")
try:
    start_time = datetime.strptime(start_text, "%Y%m%d%H%M%S %z")
    stop_time = datetime.strptime(stop_text, "%Y%m%d%H%M%S %z")
except Exception as exc:
    fail(f"XMLTV sample timezone/date parsing failed: {exc}")
if channel_text != "tvb.jade" or stop_time <= start_time:
    fail("XMLTV channel or programme interval sample did not parse correctly")
title_match = re.search(r"<title[^>]*>(.*?)</title>", tag_match.group(2),
                        re.IGNORECASE | re.DOTALL)
if not title_match or title_match.group(1).replace("&amp;", "&") != "晚间新闻 & 天气":
    fail("XMLTV programme title/entity decoding sample failed")

gradle_config = gradle_path.read_text(encoding="utf-8")
manifest = manifest_path.read_text(encoding="utf-8")
browser_path = root / "app" / "src" / "main" / "java" / "com" / "manting" / "drama" / "BrowserActivity.java"
if not browser_path.is_file():
    fail("embedded GeckoView browser activity is missing")
browser = browser_path.read_text(encoding="utf-8")
for required in ("GeckoRuntime.create", "new GeckoSession()", "new GeckoView(this)", "loadUri(target)", "https://www.bing.com/search?q=", "https://www.baidu.com/s?wd=", "https://www.google.com/search?q=", "https://duckduckgo.com/?q=", "createTab(", "switchTab(", "goBack()", "goForward()"):
    if required not in browser:
        fail(f"embedded GeckoView browser is missing required capability: {required}")
if "org.mozilla.geckoview:geckoview:162.0.20261218144139" not in gradle_config or "maven.mozilla.org/maven2" not in (root / "settings.gradle").read_text(encoding="utf-8"):
    fail("Mozilla GeckoView dependency or Maven repository is missing")
root_gradle = root_gradle_path.read_text(encoding="utf-8")
workflow_config = workflow_path.read_text(encoding="utf-8")
if "com.android.application' version '9.1.1'" not in root_gradle:
    fail("Android Gradle Plugin 9.1.1 is required by the resolved AndroidX Core metadata")
if "gradle-version: '9.3.1'" not in workflow_config or "platforms;android-37.0" not in workflow_config:
    fail("APK workflow must use Gradle 9.3.1 and install Android SDK 37")
if "JavaVersion.VERSION_17" not in gradle_config or "minSdk 26" not in gradle_config:
    fail("GeckoView Java 17 and Android 8+ compatibility configuration is missing")
if 'android:name=".BrowserActivity"' not in manifest or '"互联网"' not in java:
    fail("embedded browser is not registered and reachable from Manting navigation")

if not local_media_path.is_file():
    fail("USB/local media centre activity is missing")
local_media = local_media_path.read_text(encoding="utf-8")
for required in ("ACTION_OPEN_DOCUMENT_TREE", "takePersistableUriPermission", "DocumentFile.fromTreeUri",
                 "MAX_MEDIA_ITEMS", '"mp3"', '"m4a"', '"mp4"', '"mkv"', "scanAllTrees",
                 "EXTRA_FORCE_PICKER", "PlayerActivity.EXTRA_URL", "EXTRA_PLAYLIST_FILE"):
    if required not in local_media:
        fail(f"USB/local media centre is missing required SAF scan/playback feature: {required}")
if "androidx.documentfile:documentfile:1.0.1" not in gradle_config:
    fail("AndroidX DocumentFile dependency is required for SAF tree scanning")
if 'android:name=".LocalMediaActivity"' not in manifest:
    fail("Android manifest is missing the local media centre activity")
player_source_for_local = player_path.read_text(encoding="utf-8")
for required in ('"content".equalsIgnoreCase(scheme)', 'DefaultDataSource.Factory',
                 "EXTRA_PLAYLIST_FILE", "setMediaItems(playlistItems, playlistStartIndex, resumePositionMs)"):
    if required not in player_source_for_local:
        fail(f"player does not support local content URI playback: {required}")
if "ACTION_MEDIA_MOUNTED" not in java or "openLocalMedia(true)" not in java:
    fail("USB insertion prompt is missing from the TV home activity")
if "ACTION_MEDIA_MOUNTED" not in local_media:
    fail("USB insertion prompt is missing while the local media centre is open")

if "play.setOnClickListener" not in java:
    fail("music status control must have a working action")
if "scheduleMusicHealthCheck" not in java or "enqueueUniquePeriodicWork" not in java:
    fail("daily music health check is not scheduled")
music_worker = music_worker_path.read_text(encoding="utf-8")
for required in ("freeVerified", "licenseVerified", "playableVerified", "Range", "no_verified_sources", "ProxySettings.createClient(context)"):
    if required not in music_worker:
        fail(f"daily music worker is missing validation: {required}")

proxy = proxy_path.read_text(encoding="utf-8")
proxy_ui = proxy_activity_path.read_text(encoding="utf-8")
player = player_path.read_text(encoding="utf-8")
if "Build.VERSION.SDK_INT" in proxy and "import android.os.Build;" not in proxy:
    fail("proxy code references Build.VERSION without importing Android Build")
for required in ("AndroidKeyStore", "AES/GCM/NoPadding", "Proxy.Type.SOCKS", "Proxy.Type.HTTP", "WebViewFeature.PROXY_OVERRIDE"):
    if required not in proxy:
        fail(f"local proxy implementation is missing: {required}")
for forbidden in ("/api/proxy-subscription", "subscriptionUrl", "apiBase"):
    if forbidden in proxy_ui:
        fail(f"proxy settings must not upload private subscription data: {forbidden}")
if "OkHttpDataSource.Factory(ProxySettings.createClient(this))" not in player:
    fail("media playback is not connected to the local proxy client")

portal = portal_path.read_text(encoding="utf-8")
if "ProxySettings.applyWebViewProxy" not in portal:
    fail("official portal WebView does not apply supported local HTTP proxy settings")
for required in ("MIXED_CONTENT_NEVER_ALLOW", "setSafeBrowsingEnabled(true)", "handler.cancel()", "startsWith(\"https://\")"):
    if required not in portal:
        fail(f"official portal browser is missing security control: {required}")
if "handler.proceed()" in portal:
    fail("official portal browser must never bypass TLS certificate errors")

for required in ("compileSdk 37", "minSdk 26", "targetSdk 28", "versionCode 12", "androidx.webkit:webkit:1.12.1", "media3-datasource-okhttp:1.11.1", "androidx.work:work-runtime:2.10.0"):
    if required not in gradle_config:
        fail(f"Android build configuration is missing Konka compatibility setting: {required}")

for required in ("System.getenv('HOME') + '/.android/debug.keystore'", "signingConfig signingConfigs.debug", "storeType 'JKS'"):
    if required not in gradle_config:
        fail(f"APK signing configuration is not bound to the cached debug keystore: {required}")

if 'android:name=".PortalActivity"' not in manifest:
    fail("official portal browser activity is not registered")
for required in ('android:label="曼婷专享港剧"', 'android.permission.INTERNET', 'LEANBACK_LAUNCHER'):
    if required not in manifest:
        fail(f"Android manifest is missing required entry: {required}")

print(f"PASS: catalog JSON; {len(items)} unique catalogue entries; HTTPS policy; one approved 月光淡紫 theme; built-in wallpaper library; embedded high-resolution heroine WEBP; no custom wallpaper upload; ad-free app UI; HTTPS portal browser security; Android 9 API compatibility; local encrypted proxy; no proxy credential upload; embedded JPEG; Android TV manifest.")
