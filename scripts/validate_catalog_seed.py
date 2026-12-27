#!/usr/bin/env python3
"""Ensure the official content catalogue is actually shipped inside the Android APK."""
import argparse
import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "MantingDrama/catalog/catalog.json"
SEED = ROOT / "MantingDrama/app/src/main/assets/catalog-seed.json"
MAIN = ROOT / "MantingDrama/app/src/main/java/com/manting/drama/MainActivity.java"
REQUIRED_ID = "tvb-official-mingyuanzu-ep01"


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def validate(apk=None):
    catalog = read_json(CATALOG)
    seed = read_json(SEED)
    if catalog != seed:
        raise SystemExit("Bundled catalogue seed differs from the reviewed catalogue; update both files together.")
    entries = [item for item in seed.get("items", []) if item.get("id") == REQUIRED_ID]
    if len(entries) != 1:
        raise SystemExit("The bundled catalogue must contain exactly one official TVB episode entry.")
    item = entries[0]
    if item.get("sourceType") != "official_portal" or item.get("externalPlayer") != "youtube_embedded_player":
        raise SystemExit("TVB entry must use the official external player only.")
    if item.get("playableVerified") is not False or item.get("playbackUrl"):
        raise SystemExit("TVB external player must not be mislabelled as an authorized native media stream.")
    if not item.get("portalVerified") or not item.get("evidenceUrl"):
        raise SystemExit("TVB official portal evidence is missing.")
    if item.get("platformAdsMayAppear") is not True:
        raise SystemExit("External platform ad disclosure must remain visible.")
    main_source = MAIN.read_text(encoding="utf-8")
    if 'getAssets().open("catalog-seed.json")' not in main_source:
        raise SystemExit("The Android app does not load the bundled content seed.")
    if 'boolean showOnHome = "首页".equals(category);' not in main_source:
        raise SystemExit("The official TVB episode is not surfaced on the app home page.")
    if 'if(adSlotView!=null)adSlotView.setVisibility(View.GONE);' not in main_source:
        raise SystemExit("The app's own ad slot is not hard-disabled.")
    if 'getAssets().open("themes.json")' not in main_source:
        raise SystemExit("The app does not load its bundled theme presets.")
    themes = read_json(ROOT / "MantingDrama/app/src/main/assets/themes.json")
    names = [item.get("name") for item in themes.get("themes", [])]
    expected_names = ["月下樱庭", "紫藤茶寮", "湖畔晚霞", "灯影书阁", "水墨花庭"]
    if themes.get("defaultTheme") != "月下樱庭" or names != expected_names:
        raise SystemExit("The bundled warm-lavender theme set or default theme does not match the approved Manting design.")
    if "REQUEST_CUSTOM_WALLPAPER" not in main_source or "ACTION_OPEN_DOCUMENT" not in main_source or "takePersistableUriPermission" not in main_source:
        raise SystemExit("The app does not support selecting and retaining a custom wallpaper from device storage.")
    if apk:
        with zipfile.ZipFile(apk) as archive:
            embedded = json.loads(archive.read("assets/catalog-seed.json").decode("utf-8"))
            embedded_themes = json.loads(archive.read("assets/themes.json").decode("utf-8"))
            names_in_apk = archive.namelist()
        if embedded != seed:
            raise SystemExit("The APK's embedded catalogue does not match the reviewed seed.")
        if embedded_themes != themes:
            raise SystemExit("The APK's embedded theme presets differ from the reviewed theme asset.")
        if not any(path.startswith("res/drawable-nodpi") and path.endswith("moon_launcher.jpg") for path in names_in_apk):
            raise SystemExit("The APK is missing the packaged Moonlight launcher artwork.")
    print(f"Bundled catalogue and {len(names)} theme presets verified; launcher artwork is packaged.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", help="Optional built APK to inspect")
    args = parser.parse_args()
    validate(args.apk)
