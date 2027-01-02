#!/usr/bin/env python3
"""Validate the real Android emulator screenshot produced by the API 28 smoke test."""
import struct
import sys
from pathlib import Path

path = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("build-diagnostics/manting-home.png")
if not path.is_file():
    raise SystemExit(f"FAIL: emulator screenshot is missing: {path}")
data = path.read_bytes()
if len(data) < 1024 or data[:8] != b"\x89PNG\r\n\x1a\n":
    raise SystemExit("FAIL: emulator screenshot is not a valid, non-empty PNG")
width, height = struct.unpack(">II", data[16:24])
if width < 1280 or height < 720:
    raise SystemExit(f"FAIL: screenshot resolution is too small for TV visual acceptance: {width}x{height}")
if not any(data[i:i+4] == b"IDAT" for i in range(8, len(data)-4)):
    raise SystemExit("FAIL: screenshot has no PNG image data")
print(f"PASS: real Android emulator screenshot captured ({width}x{height}, {len(data)} bytes)")
