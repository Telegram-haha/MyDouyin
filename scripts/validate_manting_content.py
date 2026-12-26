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
REJECTED_REVIEW = "rejected_sensationalized"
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
    if item.get("historicalAccuracyReview") == REJECTED_REVIEW:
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
    items = data.get("items", [])
    if not isinstance(items, list):
        raise SystemExit("内容过滤失败：catalog.items 必须为数组")
    blocked = [item.get("id", item.get("title", "<unknown>"))
               for item in items if is_excluded(item)]
    if blocked:
        raise SystemExit("内容过滤失败：目录含有被禁止的抗战神剧：" + ", ".join(blocked))
    unreviewed = [
        item.get("id", item.get("title", "<unknown>"))
        for item in items
        if requires_historical_review(item)
        and item.get("historicalAccuracyReview") != APPROVED_REVIEW
    ]
    if unreviewed:
        raise SystemExit("内容过滤失败：抗战题材内容未经史实审核，必须隐藏：" + ", ".join(unreviewed))
    print(f"内容质量过滤通过：检查 {len(items)} 项；未发现抗战神剧，抗战题材均已通过史实审核。")


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else "MantingDrama/catalog/catalog.json"
    validate_catalog(target)
