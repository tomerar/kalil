#!/usr/bin/env python3
"""Publish a local beta as the GitHub **Latest** release (T454, D-50, B21).

Credentials: none in this script or the repo. Requests go through the session's authenticated
proxy (or `GITHUB_TOKEN` from the environment if one is set by the caller); nothing is written to disk.

Usage (from android/, after :app:assembleRelease and release_smoke.py):
  python3 scripts/publish_release.py --version 1.4.0 --run 104 --sha <main sha> --notes-file notes.md
  python3 scripts/publish_release.py --dry-run      # checks the API and the upload host, publishes nothing

Exit codes: 0 published (or dry run OK), 2 uploads blocked → use the chat-file fallback (ops/local-release.md §5).
"""
import argparse
import json
import os
import pathlib
import sys
import urllib.error
import urllib.request

REPO = "tomerar/kalil"
API = f"https://api.github.com/repos/{REPO}"
UPLOADS = f"https://uploads.github.com/repos/{REPO}"
ROOT = pathlib.Path(__file__).resolve().parent.parent
APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
MAPPING = ROOT / "app/build/outputs/mapping/release/mapping.txt"


def call(method, url, body=None, content_type="application/json"):
    data = body if isinstance(body, (bytes, type(None))) else json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Accept", "application/vnd.github+json")
    if data is not None:
        req.add_header("Content-Type", content_type)
    token = os.environ.get("GITHUB_TOKEN")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        text = e.read().decode(errors="replace")
        try:
            return e.code, json.loads(text)
        except json.JSONDecodeError:
            return e.code, {"message": text[:300]}


def uploads_allowed():
    """A binary probe against a release id that can't exist: 404/422 = the host accepts binaries."""
    status, body = call("POST", f"{UPLOADS}/releases/0/assets?name=probe.bin", b"\0", "application/octet-stream")
    return status in (401, 404, 422), status, body.get("message", "")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--version")
    p.add_argument("--run", type=int)
    p.add_argument("--sha")
    p.add_argument("--notes-file")
    p.add_argument("--dry-run", action="store_true")
    a = p.parse_args()

    status, latest = call("GET", f"{API}/releases/latest")
    print(f"API: GET releases/latest → {status} ({latest.get('tag_name')})")
    ok, up_status, msg = uploads_allowed()
    print(f"Uploads: binary probe → {up_status} {msg[:120]}")
    if a.dry_run:
        return 0 if (status == 200 and ok) else 2
    if not ok:
        print("BLOCKED: asset uploads are refused here → send kalil-beta.apk as a chat file (local-release.md §5).")
        return 2
    if not (a.version and a.run and a.sha and APK.exists()):
        sys.exit("need --version, --run, --sha and a built release APK")

    tag = f"beta-{a.version}.{a.run}"
    notes = pathlib.Path(a.notes_file).read_text() if a.notes_file else f"Kalil beta {a.version}"
    status, rel = call("POST", f"{API}/releases", {
        "tag_name": tag, "target_commitish": a.sha, "name": f"Kalil beta {a.version} (#{a.run}, local build)",
        "body": notes, "make_latest": "true",
    })
    if status != 201:
        sys.exit(f"create release failed: {status} {rel.get('message')}")
    assets = [(APK, "kalil-beta.apk"), (APK, f"kalil-beta-{a.version}.{a.run}.apk"),
              (MAPPING, f"kalil-beta-{a.version}.{a.run}-mapping.txt")]
    for path, name in assets:
        kind = "text/plain" if name.endswith(".txt") else "application/vnd.android.package-archive"
        s, b = call("POST", f"{UPLOADS}/releases/{rel['id']}/assets?name={name}", path.read_bytes(), kind)
        if s != 201:
            sys.exit(f"upload {name} failed: {s} {b.get('message')} — release {tag} exists without it; fix by hand")
    s, latest = call("GET", f"{API}/releases/latest")
    names = [x["name"] for x in latest.get("assets", [])]
    print(f"Latest = {latest.get('tag_name')} with {names}")
    return 0 if latest.get("tag_name") == tag and "kalil-beta.apk" in names else 1


if __name__ == "__main__":
    sys.exit(main())
