# 曼婷专享港剧

Android TV application for a carefully curated Asian-video catalogue. The app targets the user's low-memory Android TV/projector environment and prioritizes legal, genuinely free sources.

## Content and playback policy

- Display a title as an in-app playable item only when its source is authorized, currently free, accessible in the user's region, and its playback route has actually been verified.
- Official portals may be listed separately as **official viewing entrances**. A portal page is not represented as a direct live stream.
- Never scrape private APIs, bypass DRM, defeat subscription or regional restrictions, or invent stream URLs.
- If a source is paid, unlicensed, inaccessible, broken, or unverified, keep it out of the playable catalogue.

## Current implementation

- Android TV landscape interface with category navigation, search, favorites, recent history, and remote-control focus states.
- Five visual theme palettes, 20 distinct offline moonlit vector scenes, and persistent custom-wallpaper selection. The user's original moonlit swordswoman artwork is embedded as a compact 256×144 WEBP home-hero image (about 3.7 KB); the separate 20-photo collage is recovered but not yet embedded as 20 individual photo wallpapers.
- Media3/ExoPlayer playback activity with HLS, DASH, progressive MP4, and audio playback modules; low-memory buffer limits and verified-route failover.
- Local favorites and up to 100 recent viewing-history entries.
- Music category shell; Media3 can handle audio formats, but no track is shown until its free access, authorization, and playback are verified.
- TVBox-style standard MacCMS JSON, M3U channel and XMLTV EPG address import; source tests and catalogue refresh use the locally configured HTTP/SOCKS5 proxy.
- Static catalogue fallback and optional Cloudflare Worker/D1 catalogue API.
- The catalogue currently contains 43 official portal entries only; it does **not** yet contain a verified playable drama/live-stream feed. There are currently zero entries that pass all free, licensed and playable checks.
- Cloudflare Worker code and admin UI exist, including a 15-minute / 5-failure admin-login limit. Production deployment still requires the owner's Cloudflare account, a D1 database, and secrets configured in GitHub Actions.

## Verification status

An earlier 2.7 build compiled and signed successfully, and the Android 9 emulator booted. That smoke test then failed because its multi-line loop was split into separate shell invocations by the emulator action (`expecting done`); the script was simplified to POSIX single-line commands. The corrected latest-commit emulator result is still pending. The target projector has not been tested. CI success is not a claim that the product is complete.

## Next gates

1. Configure Cloudflare deployment secrets and deploy Worker + D1.
2. Add only provider feeds or entries with documented free access, rights/source attribution, regional restrictions, and playback checks.
3. Split the recovered 20-photo moon wallpaper collage into individual images and package them efficiently; 20 vector scenes remain available as lightweight offline fallbacks.
4. Test installation, remote-control navigation, memory use, HLS/DASH/MP4 playback, network failures, and updates on the target Android 9 / 32-bit ARM projector.
5. Create a stable release-signing key under the owner's control before publishing a production APK; the current APK uses a persistent personal debug key and is for testing only.
