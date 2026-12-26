import json
import tempfile
import unittest
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import export_manting_catalog as exporter


class ExportTests(unittest.TestCase):
    def test_unverified_and_portal_records_never_export_as_live(self):
        data = {"items": [
            {"id": "portal", "title": "Official portal", "kind": "live",
             "status": "approved", "rightsVerified": False,
             "playbackVerified": False, "playbackUrl": "https://example.org/live.m3u8"},
            {"id": "candidate", "title": "Candidate", "kind": "live",
             "status": "unverified_quarantined", "rightsVerified": False,
             "playbackVerified": False, "playbackUrl": "https://example.org/x.m3u8"}
        ]}
        with tempfile.TemporaryDirectory() as tmp:
            exporter.export_catalog(data, Path(tmp))
            payload = json.loads((Path(tmp) / "manting-catalog.json").read_text())
            self.assertEqual(payload["items"], [])
            self.assertEqual((Path(tmp) / "live.m3u").read_text(), "#EXTM3U\n")
            self.assertEqual((Path(tmp) / "live.txt").read_text(), "")
            tvbox = json.loads((Path(tmp) / "tvbox-compatible.json").read_text())
            self.assertEqual(tvbox["lives"], [])

    def test_only_rights_and_playback_approved_stream_exports(self):
        data = {"items": [{
            "id": "ok", "title": "Approved News", "kind": "live", "category": "News",
            "status": "approved", "rightsVerified": True,
            "playbackVerified": True, "playbackUrl": "https://example.org/live.m3u8"
        }]}
        with tempfile.TemporaryDirectory() as tmp:
            exporter.export_catalog(data, Path(tmp))
            self.assertIn("Approved News", (Path(tmp) / "live.m3u").read_text())
            self.assertIn("https://example.org/live.m3u8", (Path(tmp) / "live.txt").read_text())


if __name__ == "__main__":
    unittest.main()
