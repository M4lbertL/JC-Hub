#!/usr/bin/env python3
"""Offline verifier for a JC Hub release-assets directory (no network or uploads)."""
import hashlib
import json
import pathlib
import sys

def digest(p):
    with p.open("rb") as f:
        h = hashlib.sha256()
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
        return h.hexdigest()

def main():
    root = pathlib.Path(sys.argv[1])
    catalog = json.loads((root / "release-manifest.json").read_text())
    expected = {}
    for line in (root / "SHA256SUMS.txt").read_text().splitlines():
        sha, name = line.split("  ", 1)
        if pathlib.Path(name).name != name or name in expected:
            raise ValueError(f"invalid filename: {name}")
        expected[name] = sha
    for name, sha in expected.items():
        assert digest(root / name) == sha, name
    apk_names = set()
    for entry in catalog["apks"]:
        name = entry["asset"]
        assert name not in apk_names and expected[name] == entry["sha256"], name
        assert (root / name).stat().st_size == entry["size_bytes"], name
        apk_names.add(name)
    assert apk_names == {p.name for p in root.glob("*.apk")}, "APK inventory mismatch"
    print(f"Verified {len(expected)} assets, including {len(apk_names)} APKs.")
if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: verify_release.py RELEASE_DIRECTORY")
    main()
