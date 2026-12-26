import json
import tempfile
import unittest
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import validate_manting_content as validator


class ContentPolicyTests(unittest.TestCase):
    def test_unreviewed_sino_japanese_war_title_is_rejected_from_recommendations(self):
        data = {"items": [], "hotRecommendations": [
            {"id": "x", "title": "抗日战争纪录片"}
        ]}
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "catalog.json"
            path.write_text(json.dumps(data, ensure_ascii=False), encoding="utf-8")
            with self.assertRaises(SystemExit):
                validator.validate_catalog(path)

    def test_approved_historical_work_can_pass(self):
        item = {"id": "x", "title": "中国抗日战争史纪录片",
                "historicalAccuracyReview": "approved"}
        self.assertTrue(validator.requires_historical_review(item))
        self.assertFalse(validator.is_excluded(item))

    def test_unrelated_war_topic_is_not_excluded(self):
        item = {"title": "欧洲中世纪战争纪录片"}
        self.assertFalse(validator.requires_historical_review(item))
        self.assertFalse(validator.is_excluded(item))


if __name__ == "__main__":
    unittest.main()
