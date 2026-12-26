import json
import tempfile
import unittest
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import import_tvbox_sources as parser


class ImportTests(unittest.TestCase):
    def test_m3u_quarantines_stream(self):
        rows = parser.parse_m3u('#EXTM3U\n#EXTINF:-1 group-title="News" tvg-id="n1",News One\nhttps://example.org/live.m3u8\n', "fixture")
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["status"], "unverified_quarantined")
        self.assertFalse(rows[0]["rightsVerified"])
        self.assertEqual(rows[0]["group"], "News")

    def test_tvbox_does_not_execute_spider(self):
        rows = parser.parse_tvbox_json({"sites":[{"name":"demo","key":"d","jar":"https://bad.example/spider.jar","api":"https://api.example"}]}, "fixture")
        self.assertEqual(rows[0]["kind"], "site")
        self.assertTrue(rows[0]["executableIgnored"])
        self.assertTrue(rows[0]["spiderPresent"])

    def test_xmltv_metadata(self):
        rows = parser.parse_xmltv('<tv><channel id="x"><display-name>Channel X</display-name></channel><programme channel="x" start="20261227000000 +0000"><title>Show</title></programme></tv>', "fixture")
        self.assertEqual(len(rows), 2)
        self.assertEqual(rows[1]["programmeTitle"], "Show")


if __name__ == "__main__":
    unittest.main()
