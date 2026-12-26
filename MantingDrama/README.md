# 曼婷专享港剧

Android TV application for a carefully curated Asian-video catalogue. The app targets the user's low-memory Android TV/projector environment and prioritizes legal, genuinely free sources.

## Content and playback policy

- Display a title as an in-app playable item only when its source is authorized, currently free, accessible in the user's region, and its playback route has actually been verified.
- Official portals may be listed separately as **official viewing entrances**. A portal page is not represented as a direct live stream.
- Never scrape private APIs, bypass DRM, defeat subscription or regional restrictions, or invent stream URLs.
- If a source is paid, unlicensed, inaccessible, broken, or unverified, keep it out of the playable catalogue.

## Current implementation

- Android TV landscape interface with category navigation and search.
- Media3/ExoPlayer playback activity with HLS, DASH, progressive MP4, and audio playback modules; low-memory buffer limits and verified-route failover.
- Local favorites and up to 100 recent viewing-history entries.
- Music category shell; Media3 can handle audio formats, but no track is shown until its free access, authorization, and playback are verified.
- Static catalogue fallback and optional Cloudflare Worker/D1 catalogue API.
- The catalogue currently contains official portal entries only; it does **not** yet contain a verified playable drama/live-stream feed.
- Cloudflare Worker code and admin UI exist, including a 15-minute / 5-failure admin-login limit. Production deployment still requires the owner's Cloudflare account, a D1 database, and secrets configured in GitHub Actions.

## Verification status

GitHub Actions run 72 successfully compiled and packaged the player, favorites/history, music category shell, low-memory buffering, and verified-route failover. The APK has not yet been tested on the target projector or against authorized live HLS/DASH/MP4/audio sources. CI success is not a claim that the product is complete.

## Next gates

1. Configure Cloudflare deployment secrets and deploy Worker + D1.
2. Add only provider feeds or entries with documented free access, rights/source attribution, regional restrictions, and playback checks.
3. Integrate the original banner artwork and 20 wallpaper images into the APK.
4. Test installation, remote-control navigation, memory use, HLS/DASH/MP4 playback, network failures, and updates on the target Android 9 / 32-bit ARM projector.
5. Create a stable release-signing key under the owner's control before publishing a production APK.
