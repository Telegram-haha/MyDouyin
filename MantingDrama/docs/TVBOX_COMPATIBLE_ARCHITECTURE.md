# 曼婷专享港剧：TVBox 兼容能力、自主界面架构

## 产品定位

Manting is a native Android TV experience with a TVBox-compatible resource ingestion layer. It is not a TVBox skin and does not embed an untrusted third-party TVBox configuration wholesale.

- Keep Manting's own home, category, search, detail, player, favorites, history, music and remote-control UX.
- Reuse well-documented data concepts: sites, categories, search, detail, episodes, playback candidates, live groups, EPG, parsers and source health.
- Normalize all sources into Manting's own versioned catalog model.
- Generate Manting JSON plus interoperable M3U, TXT and XMLTV/EPG exports from the normalized catalog.

## Adapter types

1. `official_api`: documented broadcaster/archive APIs and public catalog APIs.
2. `public_metadata_html`: metadata-only pages, subject to robots.txt, same-host allowlist, request limits and rate limits.
3. `rss_atom`: public feed metadata.
4. `tvbox_json_import`: parse configuration data only; never execute remote Spider/JAR/JS/Python code.
5. `m3u_import`: parse channel names, group-title, tvg-id, logo and candidate URL; candidate URLs remain quarantined until rights and playback review.
6. `txt_import`: parse channel lists as unverified candidates.
7. `xmltv_epg_import`: parse channel/programme metadata and schedule.
8. `official_portal`: link to a broadcaster's official player when native embedding/reuse is not authorized.

## Canonical records

Every record must retain:
- stable Manting ID, title, content type, category, language and region;
- source ID, original page URL, source attribution and discovery timestamp;
- rights status, evidence URL, license name, attribution requirements and territory;
- access mode (native stream, official portal, metadata-only);
- playback verification status, last checked time, response/codec result and failure reason;
- moderation state and review history.

Unverified candidates are never exposed as playable content. A public URL, an open M3U list, or a community configuration is discovery evidence only, not proof of rights.

## Source health and scheduling

- Run metadata discovery on a conservative schedule (daily by default; source-specific minimum intervals apply).
- Respect robots.txt, documented API limits, same-host allowlists, HTTPS, bounded response sizes, timeouts and backoff.
- Health checks record reachability and response latency; they do not grant copyright permission.
- Test approved playback endpoints separately for reachability, codec/container support, seek behavior and Android 9 / ARMv7 compatibility.
- Deduplicate by normalized title, year, season/episode identifiers and canonical source URL; preserve multiple independent approved sources.
- Quarantine failures and retain the last known-good catalog snapshot for rollback.

## Export formats

- Manting JSON: full canonical metadata, rights evidence, moderation and health state.
- M3U: only approved live channels; preserve group-title, tvg-id, tvg-name and approved logo metadata.
- TXT: only approved channel entries, with clear group headings.
- XMLTV: EPG channel and programme schedule metadata; no media URLs.
- TVBox-style JSON: optional compatibility export of approved sites/live metadata only. Never ship remote executable Spider code or unreviewed parse rules.

## Trust and execution model

Third-party TVBox configs may contain remote scripts, JARs, parsers, proxy settings, headers or dynamic URL extraction rules. Treat all imported configuration and code as untrusted data. Do not execute it in the app or CI. Implement reviewed native adapters with explicit host allowlists and narrow capabilities instead.

Do not bypass login, subscriptions, paywalls, DRM, anti-bot challenges, or regional licensing controls. Do not scrape or redistribute commercial media streams without authorization. Use official portal fallback where permitted.

## Content policy gates

- Rights review is per title/episode/channel and per target territory.
- The user's Sino-Japanese War content rules apply before publication across discovery, search, recommendations, detail pages and exports: reject fictionalized or distorted-history entertainment and incitement/demonization; allow evidence-based historical works only after review.
- Music tracks require explicit permission for third-party in-app playback; free listening on another platform is not enough.

## Acceptance gates before release

1. Adapter unit tests and fixture tests pass.
2. Import parsers reject malformed and executable payloads safely.
3. Rights/moderation filters are applied to every surface and export.
4. Scheduler, deduplication, health scoring and rollback are tested.
5. At least one approved VOD stream and one approved live channel pass real playback tests.
6. Android 9 / 32-bit ARM device playback and low-memory behavior are verified.
7. No release APK is produced until the core feature and device acceptance gates are met.
