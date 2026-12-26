# 曼婷专享港剧

Android TV client project for a curated Asian-video catalogue.

## Planned catalogue
- Hong Kong, Japanese, Korean, Thai, mainland Chinese and Taiwanese dramas
- Korean short-form dramas and vertical mini-series
- AI-novel adaptations and AI-generated short dramas
- Movies, animation, variety shows and documentaries

## Strict visibility policy
The app must show an item only when its source is verified as authorized, currently free to watch, and actually playable. Membership-only, unavailable, broken, unverified, or inaccessible entries must be omitted from the user-facing catalogue. A title should expose multiple routes only when each route has passed playback checks. Failed routes should be hidden and a working backup route preferred.

## Current build status
This branch currently contains the TV-friendly category/search shell only. It does not yet contain a verified catalogue, playable stream URLs, multi-route playback, or automatic source-health checks. The UI intentionally shows an empty state rather than fabricated titles or links.

## Next implementation gate
A real provider feed or an explicitly authorized public catalogue/API is required before adding playable titles. The feed contract must include title, category, artwork, source attribution, free/access status, and one or more playback routes. Do not scrape private APIs, bypass DRM, or treat a successful HTTP response as proof that a video plays.
