#!/usr/bin/env python3
"""Fail-closed structural and licensing-policy checks for Manting remote music catalog."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CONFIG = ROOT / "remote-config" / "music-sources.json"

def require(condition, message):
    if not condition:
        raise SystemExit("音乐目录校验失败：" + message)

def main():
    data = json.loads(CONFIG.read_text(encoding="utf-8"))
    require(data.get("schemaVersion") == 1, "schemaVersion 必须为 1")
    sources = data.get("sources")
    tracks = data.get("tracks")
    directory = data.get("sourceDirectory", [])
    require(isinstance(sources, list) and isinstance(tracks, list), "sources/tracks 必须为数组")
    require(isinstance(directory, list), "sourceDirectory 必须为数组")
    source_ids = set()
    for source in sources:
        require(isinstance(source, dict), "来源必须为对象")
        sid = source.get("id")
        require(isinstance(sid, str) and sid and sid not in source_ids, "来源ID为空或重复")
        source_ids.add(sid)
        require(source.get("enabled") is True, f"{sid} 进入可播放来源时必须显式 enabled=true")
        require(source.get("freeStatus") == "free", f"{sid} 不是已核验永久免费")
        require(source.get("membershipRequired") is False, f"{sid} 不能要求会员")
        require(source.get("licenseStatus") == "verified", f"{sid} 授权未核验")
        require(source.get("inAppPlaybackAllowed") is True, f"{sid} 未允许应用内播放")
        require(source.get("region") and source.get("regionCode"), f"{sid} 缺少来源国家/地区")
        require(source.get("evidenceUrl", "").startswith("https://"), f"{sid} 缺少授权证据链接")
        if source.get("offlineCachingAllowed") is True:
            require(source.get("licenseStatus") == "verified" and source.get("inAppPlaybackAllowed") is True,
                    f"{sid} 离线许可不能超出播放许可")

    directory_ids = set()
    for item in directory:
        require(isinstance(item, dict), "目录项必须为对象")
        sid = item.get("id")
        require(isinstance(sid, str) and sid and sid not in directory_ids, "目录ID为空或重复")
        directory_ids.add(sid)
        require(item.get("name") and item.get("region") and item.get("regionCode"),
                f"{sid} 缺少名称或地区标签")
        require(item.get("homepage", "").startswith("https://"), f"{sid} 首页必须为 HTTPS")
        if item.get("status") != "approved":
            require(sid not in source_ids, f"{sid} 未获批准却出现在可播放来源列表")
        require(item.get("inAppPlaybackAllowed") is not True or item.get("licenseStatus") == "verified",
                f"{sid} 应用内播放许可状态不一致")

    for track in tracks:
        require(isinstance(track, dict), "曲目必须为对象")
        sid = track.get("sourceId")
        require(sid in source_ids, f"曲目 {track.get('id')} 引用了未启用来源")
        require(track.get("freeVerified") is True, f"曲目 {track.get('id')} 未核实免费")
        require(track.get("membershipRequired") is False, f"曲目 {track.get('id')} 需要会员")
        require(track.get("licenseVerified") is True and track.get("inAppPlaybackAllowed") is True,
                f"曲目 {track.get('id')} 缺少应用内播放授权")
        require(track.get("license") and track.get("licenseUrl", "").startswith("https://")
                and track.get("evidenceUrl", "").startswith("https://"),
                f"曲目 {track.get('id')} 缺少具体许可或证据链接")
        require(track.get("streamUrl", "").startswith("https://"), f"曲目 {track.get('id')} 音频流必须为 HTTPS")
        source = next(item for item in sources if item["id"] == sid)
        if track.get("offlineCachingAllowed") is True:
            require(source.get("offlineCachingAllowed") is True,
                    f"曲目 {track.get('id')} 的离线权限超过来源权限")

    print(f"音乐目录校验通过：{len(sources)} 个可播放来源，{len(directory)} 个来源目录项，{len(tracks)} 首曲目。")

if __name__ == "__main__":
    main()
