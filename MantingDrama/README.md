# 曼婷专享港剧

Android TV application for a carefully curated Asian-video catalogue. The app targets the user's low-memory Android TV/projector environment and prioritizes legal, genuinely free sources.

## Content and playback policy

- Display a title as an in-app playable item only when its source is authorized, currently free, accessible in the user's region, and its playback route has actually been verified.
- Official portals may be listed separately as **official viewing entrances**. A portal page is not represented as a direct live stream.
- Never scrape private APIs, bypass DRM, defeat subscription or regional restrictions, or invent stream URLs.
- If a source is paid, unlicensed, inaccessible, broken, or unverified, keep it out of the playable catalogue.

## Current implementation

- Android TV landscape interface with category navigation, search, favorites, recent history, and remote-control focus states.
- One Moonlight Light Purple / Deep Blue Purple visual theme, 20 selectable offline moonlit wallpaper scenes (vector artwork), and persistent custom-wallpaper selection. Do not treat wallpaper scenes as multiple themes. The user's original moonlit swordswoman artwork is embedded as a compact 256×144 WEBP home-hero image (about 3.7 KB); the separate 20-photo collage is recovered but not yet embedded as 20 individual photo wallpapers.
- Media3/ExoPlayer playback activity with HLS, DASH, progressive MP4, and audio playback modules; low-memory buffer limits and verified-route failover.
- Local favorites and up to 100 recent viewing-history entries.
- Music category shell; Media3 can handle audio formats, but no track is shown until its free access, authorization, and playback are verified.
- TVBox-style standard MacCMS JSON, M3U channel and XMLTV EPG address import; source tests and catalogue refresh use the locally configured HTTP/SOCKS5 proxy.
- Static catalogue fallback and optional Cloudflare Worker/D1 catalogue API.
- The catalogue currently contains 43 official portal entries only; it does **not** yet contain a verified playable drama/live-stream feed. There are currently zero entries that pass all free, licensed and playable checks.
- Cloudflare Worker code and admin UI exist, including a 15-minute / 5-failure admin-login limit. Production deployment still requires the owner's Cloudflare account, a D1 database, and secrets configured in GitHub Actions.


## Embedded Internet browser (first implementation milestone)

- The app now contains an in-process GeckoView-based browser activity; it does not launch a separate browser app.
- Initial controls include address/search input, selectable Bing/Baidu/Google/DuckDuckGo search providers, back/forward/reload, and basic tab creation/switching/closing.
- GeckoView is bundled as an Android dependency. The project uses Petal Browser as an architectural reference only; Petal's GPL-3.0 application source is not copied into this app. Third-party notices are recorded in `THIRD_PARTY_NOTICES.md`.
- Minimum Android version is raised to API 26 to align with the selected GeckoView/Petal Android 8+ baseline; the intended Android 9/API 28 device remains within range.
- This is an early integration, not a finished browser: bookmarks, history, downloads, privacy mode, robust permission/popup handling, tab persistence and TV remote-control polish remain open.
- CI and Android 9 emulator validation are pending for this commit. The target projector has not been tested. GeckoView's memory footprint must be measured on the user's approximately 0.8 GB RAM device before release.

## Verification status

Version 2.7 (commit `68fe211`) compiled, signed, installed and launched successfully on an Android 9 / API 28 emulator; D-pad up and enter key events completed without a fatal runtime exception (GitHub Actions run `52193272745`). Version 2.7.1 adds stricter XMLTV attribute/date parsing and parser fixture checks; its new CI result is pending. The target projector has not been tested. CI success is not a claim that the product is complete.

## Next gates

1. Configure Cloudflare deployment secrets and deploy Worker + D1.
2. Add only provider feeds or entries with documented free access, rights/source attribution, regional restrictions, and playback checks.
3. The 20 selectable built-in moonlit scenes are lightweight vector wallpapers; the recovered photo collage remains an optional future photo-wallpaper pack and is not represented as 20 separate bundled photographs.
4. Test installation, remote-control navigation, memory use, HLS/DASH/MP4 playback, network failures, and updates on the target Android 9 / 32-bit ARM projector.
5. Create a stable release-signing key under the owner's control before publishing a production APK; the current APK uses a persistent personal debug key and is for testing only.
