#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.11"
# dependencies = [
#   "google-api-python-client>=2.150",
#   "google-auth>=2.35",
# ]
# ///
"""Talk to the Google Play Developer API for com.filipfrlic.alias.

Run through `uv run scripts/play_upload.py ...` (uv installs the two dependencies into a cache on
first use). Normally you do not call this directly — `scripts/release.sh` builds the bundle and
then calls it. Authentication is the service-account JSON at $ALIAS_PLAY_CREDENTIALS
(default ~/keystores/alias-play-service-account.json); the account
alias-service-account@alias-424922.iam.gserviceaccount.com has "Release to production" on the app.

Subcommands:
  latest-version-code            print the highest versionCode Play knows about, on any track
  upload AAB --version-code N    upload the bundle (+ R8 mapping) and roll it out on a track
  promote --from internal        put the release that is on one track onto another (default
                                 production), with its release notes: ship exactly what was tested
"""

from __future__ import annotations

import argparse
import os
import sys
from pathlib import Path

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

PACKAGE = "com.filipfrlic.alias"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"
DEFAULT_CREDENTIALS = Path.home() / "keystores" / "alias-play-service-account.json"


def service():
    path = Path(os.environ.get("ALIAS_PLAY_CREDENTIALS", DEFAULT_CREDENTIALS)).expanduser()
    if not path.is_file():
        sys.exit(
            f"service-account key not found at {path}\n"
            "Create one in Google Cloud Console → IAM → Service accounts → Alias service account → "
            "Keys → Add key (JSON), move it there and chmod 600 it, or point ALIAS_PLAY_CREDENTIALS at it."
        )
    creds = service_account.Credentials.from_service_account_file(str(path), scopes=[SCOPE])
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False)


def latest_version_code(api) -> int:
    edits = api.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        tracks = edits.tracks().list(packageName=PACKAGE, editId=edit_id).execute().get("tracks", [])
    finally:
        edits.delete(packageName=PACKAGE, editId=edit_id).execute()
    codes = [
        int(code)
        for track in tracks
        for release in track.get("releases", [])
        for code in release.get("versionCodes", [])
    ]
    return max(codes, default=0)


def upload(api, aab: Path, version_code: int, track: str, rollout: float, notes: Path | None, mapping: Path | None):
    edits = api.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        print(f"uploading {aab} ({aab.stat().st_size // 1024} KB) …", flush=True)
        media = MediaFileUpload(str(aab), mimetype="application/octet-stream", resumable=True)
        bundle = edits.bundles().upload(packageName=PACKAGE, editId=edit_id, media_body=media).execute()
        got = int(bundle["versionCode"])
        if got != version_code:
            raise SystemExit(f"bundle carries versionCode {got}, expected {version_code}; refusing to release it")
        print(f"  bundle accepted: versionCode {got}, sha256 {bundle.get('sha256', '?')[:16]}…")

        if mapping and mapping.is_file():
            print(f"uploading mapping {mapping} …", flush=True)
            edits.deobfuscationfiles().upload(
                packageName=PACKAGE,
                editId=edit_id,
                apkVersionCode=version_code,
                deobfuscationFileType="proguard",
                media_body=MediaFileUpload(str(mapping), mimetype="application/octet-stream", resumable=True),
            ).execute()
        else:
            print("  no mapping.txt found — crash reports for this build will not be symbolicated", file=sys.stderr)

        release = {"versionCodes": [str(version_code)], "name": str(version_code)}
        if rollout >= 1.0:
            release["status"] = "completed"
        else:
            release["status"] = "inProgress"
            release["userFraction"] = rollout
        if notes and notes.is_file():
            text = notes.read_text(encoding="utf-8").strip()
            if len(text) > 500:
                raise SystemExit(f"release notes are {len(text)} characters; Play allows 500")
            release["releaseNotes"] = [{"language": "hr-HR", "text": text}]

        edits.tracks().update(
            packageName=PACKAGE, editId=edit_id, track=track, body={"track": track, "releases": [release]}
        ).execute()
        edits.validate(packageName=PACKAGE, editId=edit_id).execute()
        edits.commit(packageName=PACKAGE, editId=edit_id).execute()
    except HttpError as e:
        try:
            edits.delete(packageName=PACKAGE, editId=edit_id).execute()
        except HttpError:
            pass
        raise SystemExit(f"Play API error: {e}")

    status = "100 %" if rollout >= 1.0 else f"{rollout:.0%} staged rollout"
    print(f"released versionCode {version_code} on the {track} track at {status}")


def promote(api, source: str, target: str, rollout: float):
    edits = api.edits()
    edit_id = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
    try:
        releases = edits.tracks().get(packageName=PACKAGE, editId=edit_id, track=source).execute().get("releases", [])
        live = [r for r in releases if r.get("status") in ("completed", "inProgress")]
        if not live:
            raise SystemExit(f"nothing released on the {source} track")
        release = {k: v for k, v in live[0].items() if k in ("versionCodes", "name", "releaseNotes")}
        if rollout >= 1.0:
            release["status"] = "completed"
        else:
            release["status"] = "inProgress"
            release["userFraction"] = rollout
        edits.tracks().update(
            packageName=PACKAGE, editId=edit_id, track=target, body={"track": target, "releases": [release]}
        ).execute()
        edits.validate(packageName=PACKAGE, editId=edit_id).execute()
        edits.commit(packageName=PACKAGE, editId=edit_id).execute()
    except HttpError as e:
        try:
            edits.delete(packageName=PACKAGE, editId=edit_id).execute()
        except HttpError:
            pass
        raise SystemExit(f"Play API error: {e}")
    status = "100 %" if rollout >= 1.0 else f"{rollout:.0%} staged rollout"
    print(f"promoted versionCode {release['versionCodes']} from {source} to {target} at {status}")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)
    sub.add_parser("latest-version-code")
    up = sub.add_parser("upload")
    up.add_argument("aab", type=Path)
    up.add_argument("--version-code", type=int, required=True)
    up.add_argument("--track", default="production", choices=["internal", "alpha", "beta", "production"])
    up.add_argument("--rollout", type=float, default=1.0, help="user fraction, 0 < x <= 1 (default 1 = everyone)")
    up.add_argument("--notes", type=Path, help="hr-HR release notes text file (max 500 chars)")
    up.add_argument("--mapping", type=Path, help="R8 mapping.txt for this build")
    pr = sub.add_parser("promote")
    pr.add_argument("--from", dest="source", default="internal", choices=["internal", "alpha", "beta"])
    pr.add_argument("--to", dest="target", default="production", choices=["alpha", "beta", "production"])
    pr.add_argument("--rollout", type=float, default=1.0)
    args = p.parse_args()

    api = service()
    if args.cmd == "latest-version-code":
        print(latest_version_code(api))
        return
    if not 0 < args.rollout <= 1:
        sys.exit("--rollout must be in (0, 1]")
    if args.cmd == "promote":
        promote(api, args.source, args.target, args.rollout)
        return
    if not args.aab.is_file():
        sys.exit(f"no such bundle: {args.aab}")
    upload(api, args.aab, args.version_code, args.track, args.rollout, args.notes, args.mapping)


if __name__ == "__main__":
    main()
