#!/usr/bin/env python3
"""Fail-closed content-quality filter for Manting Drama catalog ingestion."""
import json
import re
import sys
from pathlib import Path

EXPLICIT_REJECT = (
    "抗战神剧", "抗日神剧", "抗战雷剧", "手撕鬼子", "包子雷", "裤裆藏雷"
)
WAR_CONTEXT = ("抗战", "抗日", "敌后抗战", "中国抗日战争")
SENSATIONAL_TROPES = (
    "手撕", "徒手撕", "包子雷", "裤裆藏雷", "飞檐走壁", "轻功", "刀枪不入"
)
REJECTED_REVIEWS = {
    "rejected_sensationalized", "rejected_historical_distortion",
    "rejected_inciting_hostility", "rejected_demonization"
}
APPROVED_REVIEW = "approved"


def searchable_text(item):
    fields = ("title", "displayTitle", "description", "category", "genre",
              "contentType", "qualityLabel", "editorialNote", "tags", "keywords")
    values = []
    for key in fields:
        value = item.get(key, "")
        if isinstance(value, list):
            values.extend(str(x) for x in value)
        elif value is not None:
            values.append(str(value))
    return " ".join(values).lower()


def is_excluded(item):
    if not isinstance(item, dict):
        return False
    if item.get("historicalAccuracyReview") in REJECTED_REVIEWS:
        return True
    text = searchable_text(item)
    if any(term in text for term in EXPLICIT_REJECT):
        return True
    # Sensationalized tropes are rejected only when the item is clearly an anti-war title.
    if any(term in text for term in WAR_CONTEXT) and any(term in text for term in SENSATIONAL_TROPES):
        return True
    return False


def requires_historical_review(item):
    text = searchable_text(item)
    return any(term in text for term in WAR_CONTEXT)


def validate_catalog(path):
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    sections = []
    for key in ("items", "hotRecommendations", "recommendations"):
        value = data.get(key, [])
        if value is None:
            continue
        if not isinstance(value, list):
            raise SystemExit(f"内容过滤失败：catalog.{key} 必须为数组")
        sections.extend((key, item) for item in value)
    blocked = [f"{section}:{item.get('id', item.get('title', '<unknown>'))}"
               for section, item in sections if is_excluded(item)]
    if blocked:
        raise SystemExit("内容过滤失败：目录含有被禁止的抗战神剧：" + ", ".join(blocked))
    unreviewed = [
        f"{section}:{item.get('id', item.get('title', '<unknown>'))}"
        for section, item in sections
        if requires_historical_review(item)
        and item.get("historicalAccuracyReview") != APPROVED_REVIEW
    ]
    if unreviewed:
        raise SystemExit("内容过滤失败：抗战题材内容未经史实审核，必须隐藏：" + ", ".join(unreviewed))
    print(f"内容质量过滤通过：检查 {len(sections)} 项（目录/推荐）；未发现禁止内容，相关题材均已通过史实审核。")


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else "MantingDrama/catalog/catalog.json"
    validate_catalog(target)
