#!/usr/bin/env python3
"""Safely import TVBox-style JSON, M3U, TXT and XMLTV as quarantined metadata.

No remote Spider/JAR/JS/Python code is downloaded or executed. Playlist URLs are
retained only as unverified candidates and are never promoted to playable entries.
"""
import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "MantingDrama/catalog/import-candidates.json"
MEDIA_SCHEMES = {"http", "https", "rtsp", "rtmp"}


def clean(value, limit=1000):
    return re.sub(r"\s+", " ", str(value or "")).strip()[:limit]


def candidate(kind, title, source, url="", **extra):
    parsed = urlparse(url) if url else None
    safe_url = url if parsed and parsed.scheme in MEDIA_SCHEMES and parsed.netloc else ""
    return {
        "kind": kind, "title": clean(title, 300), "sourceFile": source,
        "candidateUrl": safe_url, "status": "unverified_quarantined",
        "rightsVerified": False, "playbackVerified": False, **extra
    }


def parse_m3u(text, source):
    rows, pending = [], None
    for line in text.splitlines():
        line = line.strip()
        if line.startswith("#EXTINF:"):
            attrs = dict(re.findall(r'([\w-]+)="([^"]*)"', line))
            title = clean(line.split(",", 1)[1] if "," in line else attrs.get("tvg-name"))
            pending = candidate("live", title or attrs.get("tvg-name"), source,
                                group=clean(attrs.get("group-title"), 120),
                                tvgId=clean(attrs.get("tvg-id"), 160),
                                logo=attrs.get("tvg-logo", "") if attrs.get("tvg-logo", "").startswith("https://") else "")
        elif line and not line.startswith("#") and pending is not None:
            parsed = urlparse(line)
            if parsed.scheme in MEDIA_SCHEMES and parsed.netloc:
                pending["candidateUrl"] = line
            rows.append(pending)
            pending = None
    if pending:
        rows.append(pending)
    return rows


def parse_txt(text, source):
    rows, group = [], "未分组"
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("#####") or line.endswith("#genre#"):
            group = clean(line.replace("#genre#", "").strip("#"), 120) or group
            continue
        if "," in line:
            title, url = line.split(",", 1)
            rows.append(candidate("live", title, source, url.strip(), group=group))
        else:
            rows.append(candidate("live", line, source, group=group))
    return rows


def parse_tvbox_json(data, source):
    rows = []
    if not isinstance(data, dict):
        raise ValueError("TVBox JSON root must be an object")
    # Parse declarative site metadata only. Never execute spider/api/ext/parser fields.
    for site in data.get("sites", []) if isinstance(data.get("sites", []), list) else []:
        if isinstance(site, dict):
            rows.append(candidate("site", site.get("name") or site.get("key"), source,
                                  siteUrl=site.get("api", "") if str(site.get("api", "")).startswith("https://") else "",
                                  siteKey=clean(site.get("key"), 160),
                                  spiderPresent=bool(site.get("jar") or site.get("spider")),
                                  executableIgnored=True))
    for group in data.get("lives", []) if isinstance(data.get("lives", []), list) else []:
        if not isinstance(group, dict):
            continue
        channels = group.get("channels", [])
        if isinstance(channels, list):
            for ch in channels:
                if isinstance(ch, list) and len(ch) >= 2:
                    rows.append(candidate("live", ch[0], source, ch[1], group=group.get("group", "")))
                elif isinstance(ch, dict):
                    rows.append(candidate("live", ch.get("name"), source, ch.get("url", ""),
                                          group=group.get("group", "")))
    return rows


def parse_xmltv(text, source):
    root = ET.fromstring(text)
    rows = []
    for ch in root.findall("channel"):
        rows.append(candidate("epg_channel", ch.get("id", ""), source,
                              displayName=clean(ch.findtext("display-name"), 200)))
    for p in root.findall("programme"):
        rows.append(candidate("epg_programme", p.get("channel", ""), source,
                              start=p.get("start", ""), stop=p.get("stop", ""),
                              programmeTitle=clean(p.findtext("title"), 300),
                              description=clean(p.findtext("desc"), 1000)))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("input")
    ap.add_argument("--format", choices=("auto", "m3u", "txt", "tvbox-json", "xmltv"), default="auto")
    ap.add_argument("--output", default=str(OUT))
    args = ap.parse_args()
    path = Path(args.input)
    raw = path.read_text(encoding="utf-8-sig")
    fmt = args.format
    if fmt == "auto":
        suffix = path.suffix.lower()
        fmt = {".m3u": "m3u", ".m3u8": "m3u", ".txt": "txt", ".json": "tvbox-json", ".xml": "xmltv"}.get(suffix)
    if fmt == "m3u": rows = parse_m3u(raw, str(path))
    elif fmt == "txt": rows = parse_txt(raw, str(path))
    elif fmt == "tvbox-json": rows = parse_tvbox_json(json.loads(raw), str(path))
    elif fmt == "xmltv": rows = parse_xmltv(raw, str(path))
    else: raise ValueError("cannot infer import format; specify --format")
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps({"schemaVersion": 1, "items": rows}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"已解析 {len(rows)} 条候选记录；全部保持未审核隔离状态：{output}")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"导入失败：{exc}", file=sys.stderr)
        raise SystemExit(2)
