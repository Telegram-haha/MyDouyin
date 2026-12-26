#!/usr/bin/env python3
"""Polite, fail-closed metadata crawler for explicitly configured public catalogues.

It collects discovery metadata only. It never extracts media URLs, downloads video/audio,
executes site scripts, logs in, solves challenges, or bypasses access controls.
"""
import argparse
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.robotparser
import urllib.request
from datetime import datetime, timezone
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CONFIG = ROOT / "MantingDrama/catalog/crawler-sources.json"
OUTPUT = ROOT / "MantingDrama/catalog/crawl-candidates.json"
USER_AGENT = "MantingMantingCatalogBot/1.0 (+public metadata discovery; contact: repository issue)"
MEDIA_EXT = re.compile(r"\.(?:m3u8|mpd|mp4|m4v|mkv|avi|mov|mp3|m4a|aac|flac|ts)(?:$|[?#])", re.I)
BLOCKED_PATH = re.compile(r"/(?:login|signin|subscribe|checkout|payment|account)(?:/|$)", re.I)


class PageParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.meta, self.links, self.title_parts = {}, [], []
        self.in_title = False
        self.jsonld = []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if tag == "title":
            self.in_title = True
        if tag == "meta":
            key = (a.get("property") or a.get("name") or "").lower()
            if key in {"og:title", "og:description", "og:image", "description",
                       "twitter:title", "twitter:description"}:
                self.meta[key] = a.get("content", "")
        if tag == "a" and a.get("href"):
            self.links.append((a.get("href"), a.get("aria-label", "")))
        if tag == "script" and a.get("type", "").lower() == "application/ld+json":
            self._capture_jsonld = True
            self._jsonld_buffer = []
        elif tag == "script":
            self._capture_jsonld = False

    def handle_endtag(self, tag):
        if tag == "title":
            self.in_title = False
        if tag == "script" and getattr(self, "_capture_jsonld", False):
            raw = "".join(getattr(self, "_jsonld_buffer", []))
            try:
                self.jsonld.append(json.loads(raw))
            except Exception:
                pass
            self._capture_jsonld = False

    def handle_data(self, data):
        if self.in_title:
            self.title_parts.append(data)
        if getattr(self, "_capture_jsonld", False):
            self._jsonld_buffer.append(data)


def load_config():
    data = json.loads(CONFIG.read_text(encoding="utf-8"))
    if data.get("schemaVersion") != 1 or not isinstance(data.get("sources"), list):
        raise ValueError("crawler source config must use schemaVersion=1 and a sources array")
    ids, hosts = set(), set()
    for source in data["sources"]:
        if not source.get("id") or source["id"] in ids:
            raise ValueError("each source needs a unique id")
        ids.add(source["id"])
        parsed = urllib.parse.urlparse(source.get("url", ""))
        if parsed.scheme != "https" or not parsed.hostname:
            raise ValueError(f"{source['id']}: only absolute HTTPS seed URLs are accepted")
        allowed = source.get("allowedHosts", [])
        if parsed.hostname not in allowed:
            raise ValueError(f"{source['id']}: seed hostname must appear in allowedHosts")
        if source.get("mode") not in {"html_metadata", "json_records"}:
            raise ValueError(f"{source['id']}: unsupported mode")
        if source.get("mode") == "json_records" and not source.get("recordsKey"):
            raise ValueError(f"{source['id']}: json_records requires recordsKey")
        hosts.update(allowed)
    return data


class AllowlistedRedirectHandler(urllib.request.HTTPRedirectHandler):
    def __init__(self, allowed_hosts):
        super().__init__()
        self.allowed_hosts = set(allowed_hosts)

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        target = urllib.parse.urlparse(newurl)
        if target.scheme != "https" or target.hostname not in self.allowed_hosts:
            raise ValueError("redirect target is outside the HTTPS host allowlist")
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def request_bytes(url, allowed_hosts, timeout=15, limit=2_000_000):
    start = urllib.parse.urlparse(url)
    if start.scheme != "https" or start.hostname not in set(allowed_hosts):
        raise ValueError("request URL is outside the HTTPS host allowlist")
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT,
                                               "Accept": "text/html,application/json;q=0.9,*/*;q=0.1"})
    opener = urllib.request.build_opener(AllowlistedRedirectHandler(allowed_hosts))
    with opener.open(req, timeout=timeout) as response:
        final = urllib.parse.urlparse(response.geturl())
        if final.scheme != "https" or final.hostname not in set(allowed_hosts):
            raise ValueError("final response URL is outside the HTTPS host allowlist")
        body = response.read(limit + 1)
        if len(body) > limit:
            raise ValueError("response exceeds configured size limit")
        return body, response.headers.get_content_type(), response.geturl()


def robots_allowed(url, cache, allowed_hosts, max_bytes):
    parts = urllib.parse.urlparse(url)
    base = f"{parts.scheme}://{parts.netloc}"
    if base not in cache:
        rp = urllib.robotparser.RobotFileParser()
        rp.set_url(base + "/robots.txt")
        try:
            body, _, _ = request_bytes(base + "/robots.txt", allowed_hosts, limit=min(256_000, max_bytes))
            rp.parse(body.decode("utf-8", "replace").splitlines())
        except Exception:
            # Fail closed when robots.txt cannot be checked.
            rp.disallow_all = True
        cache[base] = rp
    return cache[base].can_fetch(USER_AGENT, url)


def safe_url(raw, base, allowed_hosts):
    url = urllib.parse.urljoin(base, raw)
    p = urllib.parse.urlparse(url)
    if p.scheme != "https" or p.hostname not in allowed_hosts:
        return None
    if MEDIA_EXT.search(p.path) or BLOCKED_PATH.search(p.path):
        return None
    return urllib.parse.urlunparse((p.scheme, p.netloc, p.path, "", p.query, ""))


def html_candidate(source, url, body):
    parser = PageParser()
    parser.feed(body.decode("utf-8", "replace"))
    jsonld = parser.jsonld[0] if parser.jsonld else {}
    if isinstance(jsonld, list):
        jsonld = next((x for x in jsonld if isinstance(x, dict)), {})
    if not isinstance(jsonld, dict):
        jsonld = {}
    title = (parser.meta.get("og:title") or parser.meta.get("twitter:title")
             or jsonld.get("name") or " ".join(" ".join(parser.title_parts).split()))
    description = (parser.meta.get("og:description") or parser.meta.get("description")
                   or jsonld.get("description", ""))
    image = parser.meta.get("og:image", "")
    return {
        "sourceId": source["id"], "title": title[:300], "description": description[:1200],
        "pageUrl": url, "imageUrl": image if image.startswith("https://") else "",
        "contentType": source.get("contentType", "unknown"),
        "status": "needs_rights_and_playback_review",
        "rightsEvidence": [], "playbackUrl": "",
        "discoveredAt": datetime.now(timezone.utc).isoformat(),
    }


def run_source(source, robots_cache, policy):
    allowed = set(source["allowedHosts"])
    seed = safe_url(source["url"], source["url"], allowed)
    if not seed:
        raise ValueError("unsafe seed URL")
    if not robots_allowed(seed, robots_cache, allowed, int(policy.get("maximumResponseBytes", 2_000_000))):
        print(f"SKIP robots disallows {seed}", file=sys.stderr)
        return []
    time.sleep(max(2.0, float(source.get("delaySeconds", 3))))
    body, mime, final_url = request_bytes(seed, allowed, limit=int(policy.get("maximumResponseBytes", 2_000_000)))
    if source["mode"] == "json_records":
        data = json.loads(body.decode("utf-8"))
        records = data
        for key in source["recordsKey"].split("."):
            records = records.get(key, []) if isinstance(records, dict) else []
        if not isinstance(records, list):
            raise ValueError("configured JSON records path did not return an array")
        results = []
        for record in records[:int(source.get("maxRecords", 50))]:
            if not isinstance(record, dict):
                continue
            title = str(record.get(source.get("titleField", "title"), "")).strip()
            page = str(record.get(source.get("urlField", "url"), "")).strip()
            page = safe_url(page, final_url, allowed) if page else ""
            if not title or not page:
                continue
            results.append({
                "sourceId": source["id"], "title": title[:300],
                "description": str(record.get(source.get("descriptionField", "description"), ""))[:1200],
                "pageUrl": page, "imageUrl": "", "contentType": source.get("contentType", "unknown"),
                "status": "needs_rights_and_playback_review", "rightsEvidence": [],
                "playbackUrl": "", "discoveredAt": datetime.now(timezone.utc).isoformat()
            })
        return results

    if mime not in {"text/html", "application/xhtml+xml"}:
        raise ValueError(f"expected HTML, received {mime}")
    candidate = html_candidate(source, final_url, body)
    # Store only page metadata. Links are deliberately not followed or treated as media.
    return [candidate] if candidate["title"] else []


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="validate configuration without network access")
    args = ap.parse_args()
    config = load_config()
    if args.check:
        print(f"crawler config valid: {len(config['sources'])} configured source(s)")
        return
    robots_cache, candidates, errors = {}, [], []
    for source in config["sources"]:
        try:
            found = run_source(source, robots_cache, config.get("policy", {}))
            candidates.extend(found)
            print(f"{source['id']}: discovered {len(found)} metadata record(s)")
        except Exception as exc:
            errors.append({"sourceId": source["id"], "error": str(exc)})
            print(f"{source['id']}: ERROR {exc}", file=sys.stderr)
    payload = {
        "schemaVersion": 1, "generatedAt": datetime.now(timezone.utc).isoformat(),
        "notice": "Discovery metadata only. No media streams are extracted or approved.",
        "candidates": candidates, "sourceErrors": errors
    }
    OUTPUT.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {len(candidates)} candidate(s) to {OUTPUT.relative_to(ROOT)}")
    if errors:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
