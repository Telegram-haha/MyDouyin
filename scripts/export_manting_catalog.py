#!/usr/bin/env python3
"""Export only rights-cleared, playback-tested Manting records to interoperable formats."""
import argparse
import json
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_INPUT = ROOT / "MantingDrama/catalog/catalog.json"
DEFAULT_OUT = ROOT / "MantingDrama/catalog/exports"


def approved(item):
    return (isinstance(item, dict)
            and item.get("rightsVerified") is True
            and item.get("playbackVerified") is True
            and item.get("status") == "approved"
            and item.get("historicalAccuracyReview", "not_required") not in {
                "rejected_sensationalized", "rejected_historical_distortion",
                "rejected_inciting_hostility", "rejected_demonization"
            })


def export_catalog(data, out_dir):
    items = data.get("items", [])
    if not isinstance(items, list):
        raise ValueError("catalog.items must be an array")
    rows = [x for x in items if approved(x)]
    out_dir.mkdir(parents=True, exist_ok=True)

    # Manting's own JSON is the canonical safe export.
    (out_dir / "manting-catalog.json").write_text(
        json.dumps({"schemaVersion": 1, "items": rows}, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8")

    live = [x for x in rows if x.get("kind") == "live"
            and isinstance(x.get("playbackUrl"), str)
            and x["playbackUrl"].startswith("https://")]
    m3u = ["#EXTM3U"]
    txt = []
    for item in live:
        name = str(item.get("title", "Channel")).replace("\n", " ").replace(",", " ")
        group = str(item.get("category", "Live")).replace('"', "")
        url = item["playbackUrl"]
        m3u.extend([f'#EXTINF:-1 group-title="{group}",{name}', url])
        txt.append(f"{name},{url}")
    (out_dir / "live.m3u").write_text("\n".join(m3u) + "\n", encoding="utf-8")
    (out_dir / "live.txt").write_text("\n".join(txt) + ("\n" if txt else ""), encoding="utf-8")

    tvbox = {"sites": [], "lives": []}
    if live:
        tvbox["lives"] = [{"group": "已审核频道", "channels": [
            [x.get("title", "Channel"), x["playbackUrl"]] for x in live
        ]}]
    (out_dir / "tvbox-compatible.json").write_text(
        json.dumps(tvbox, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    tv = ET.Element("tv")
    epg_rows = [x for x in rows if x.get("kind") == "epg_channel"]
    for item in epg_rows:
        ch = ET.SubElement(tv, "channel", {"id": str(item.get("channelId") or item.get("id") or "")})
        ET.SubElement(ch, "display-name").text = str(item.get("title", ""))
    for item in rows:
        if item.get("kind") != "epg_programme":
            continue
        attrs = {"channel": str(item.get("channelId", ""))}
        if item.get("start"): attrs["start"] = str(item["start"])
        if item.get("stop"): attrs["stop"] = str(item["stop"])
        p = ET.SubElement(tv, "programme", attrs)
        ET.SubElement(p, "title").text = str(item.get("title", ""))
        if item.get("description"): ET.SubElement(p, "desc").text = str(item["description"])
    ET.ElementTree(tv).write(out_dir / "epg.xml", encoding="utf-8", xml_declaration=True)
    return len(rows), len(live)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", default=str(DEFAULT_INPUT))
    ap.add_argument("--output-dir", default=str(DEFAULT_OUT))
    args = ap.parse_args()
    data = json.loads(Path(args.input).read_text(encoding="utf-8"))
    count, live_count = export_catalog(data, Path(args.output_dir))
    print(f"导出完成：{count} 条已审核目录记录，{live_count} 条已授权并实测频道")
    print("未通过权利和播放双重审核的候选不会进入任何播放列表。")


if __name__ == "__main__":
    main()
