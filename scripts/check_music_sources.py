#!/usr/bin/env python3
"""Daily bounded HTTPS reachability checks for approved free music sources."""
import datetime as dt
import ipaddress
import json
import os
import socket
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONFIG = os.path.join(ROOT, "remote-config", "music-sources.json")
OUTPUT = os.path.join(ROOT, "remote-config", "music-health.json")
TIMEOUT_SECONDS = 12
MAX_BYTES = 1024

def validate_public_https(value):
    parsed = urllib.parse.urlparse(value or "")
    if parsed.scheme != "https" or not parsed.hostname or parsed.username or parsed.password:
        raise ValueError("仅允许不含凭据的 HTTPS 地址")
    if parsed.hostname.lower() == "localhost":
        raise ValueError("不允许本机地址")
    try:
        resolved = socket.getaddrinfo(parsed.hostname, parsed.port or 443, type=socket.SOCK_STREAM)
    except OSError as exc:
        raise ValueError("DNS 查询失败：" + str(exc))
    if not resolved:
        raise ValueError("DNS 未返回地址")
    for item in resolved:
        if not ipaddress.ip_address(item[4][0]).is_global:
            raise ValueError("不允许访问非公网地址")
    return parsed

def probe(url):
    parsed = validate_public_https(url)
    request = urllib.request.Request(
        urllib.parse.urlunparse(parsed),
        headers={"Range": "bytes=0-1023", "User-Agent": "MantingMusicHealthCheck/1.0"},
        method="GET",
    )
    try:
        with urllib.request.build_opener().open(request, timeout=TIMEOUT_SECONDS) as response:
            final_url = response.geturl()
            validate_public_https(final_url)
            response.read(MAX_BYTES)
            return {"ok": 200 <= response.status < 400, "httpStatus": response.status,
                    "finalHost": urllib.parse.urlparse(final_url).hostname}
    except urllib.error.HTTPError as exc:
        return {"ok": False, "httpStatus": exc.code, "error": "HTTP 错误"}
    except Exception as exc:
        return {"ok": False, "error": str(exc)[:240]}

def main():
    with open(CONFIG, "r", encoding="utf-8") as stream:
        config = json.load(stream)
    if config.get("schemaVersion") != 1 or not isinstance(config.get("sources"), list):
        raise SystemExit("音乐源配置 schema 无效")
    sources = config["sources"]
    if not sources:
        print("尚未配置音乐来源；本次每日检查无需探测，也不生成空提交。")
        return
    results = []
    for source in sources:
        item = {"id": source.get("id", ""), "name": source.get("name", "")}
        approved = (
            source.get("enabled") is True
            and source.get("freeStatus") == "free"
            and source.get("membershipRequired") is False
            and source.get("licenseStatus") == "verified"
            and source.get("inAppPlaybackAllowed") is True
        )
        if not approved:
            item.update({"status": "excluded", "reason": "免费状态或应用内播放授权未经核实"})
        else:
            try:
                result = probe(source.get("healthCheckUrl", ""))
                item.update(result)
                item["status"] = "healthy" if result.get("ok") else "unhealthy"
            except Exception as exc:
                item.update({"status": "unhealthy", "error": str(exc)[:240]})
        results.append(item)
    report = {
        "schemaVersion": 1,
        "checkedAt": dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat(),
        "status": "checked",
        "sources": results,
    }
    with open(OUTPUT, "w", encoding="utf-8") as stream:
        json.dump(report, stream, ensure_ascii=False, indent=2)
        stream.write("\n")
    print(json.dumps(report, ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
