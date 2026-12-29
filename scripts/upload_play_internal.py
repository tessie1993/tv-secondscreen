#!/usr/bin/env python3
"""Upload a signed .aab to Google Play Console Internal Testing via Android Publisher API v3.

Supports two authentication modes:
1. Keyless short-lived SA impersonation (recommended, no static JSON key on disk):
     GOOGLE_PLAY_IMPERSONATE_SA=play-ci-publisher@gen-lang-client-0472118608.iam.gserviceaccount.com \
     GOOGLE_PLAY_PROJECT_ID=gen-lang-client-0472118608 \
     .play-venv/bin/python scripts/upload_play_internal.py Samsung7SecondScreen-v1.0.2-release.aab

2. Service account JSON file or raw JSON string:
     GOOGLE_PLAY_SERVICE_ACCOUNT_JSON=/path/to/play-sa.json \
     .play-venv/bin/python scripts/upload_play_internal.py Samsung7SecondScreen-v1.0.2-release.aab
"""
import argparse
import json
import os
import re
import subprocess
import sys
import urllib.request
import zipfile


PLAY_SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def extract_version_name(aab_path: str, explicit_version_name: str | None = None) -> str:
    """Resolve the Play release version label from CLI override, AAB filename, or AAB manifest."""
    if explicit_version_name and explicit_version_name.strip():
        raw = explicit_version_name.strip()
        return raw if raw.startswith("v") else f"v{raw}"

    basename = os.path.basename(aab_path)
    filename_match = re.search(r"v(\d+(?:\.\d+)+)", basename)
    if filename_match:
        return f"v{filename_match.group(1)}"

    # Fallback: scan base/manifest/AndroidManifest.xml protobuf inside the AAB for versionName string
    if os.path.isfile(aab_path):
        try:
            with zipfile.ZipFile(aab_path, "r") as zf:
                if "base/manifest/AndroidManifest.xml" in zf.namelist():
                    manifest_bytes = zf.read("base/manifest/AndroidManifest.xml")
                    # In AAB proto manifest, attribute name 'versionName' is closely followed by its UTF-8 value
                    proto_match = re.search(
                        rb"versionName.{0,32}?(\d+\.\d+(?:\.\d+)*)",
                        manifest_bytes,
                        flags=re.DOTALL,
                    )
                    if proto_match:
                        return f"v{proto_match.group(1).decode('ascii')}"
        except (OSError, zipfile.BadZipFile):
            pass

    return "release"


def format_release_name(version_name: str, version_code: int | str) -> str:
    label = version_name.strip() if version_name else "release"
    return f"{label} ({version_code})"


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Upload a signed .aab to Google Play Console via Android Publisher API v3."
    )
    parser.add_argument("aab_path", help="Path to the signed .aab file")
    parser.add_argument(
        "package_name",
        nargs="?",
        default="com.bear2bear.secondscreentv",
        help="Android applicationId / package name (default: com.bear2bear.secondscreentv)",
    )
    parser.add_argument(
        "track",
        nargs="?",
        default="internal",
        help="Play Console track name (default: internal)",
    )
    parser.add_argument(
        "--version-name",
        dest="version_name",
        default=None,
        help="Release version name (e.g. 1.0.2 or v1.0.2). Auto-detected from AAB filename/manifest if omitted.",
    )
    return parser.parse_args(argv)


def load_impersonated_credentials(sa_email: str, project_id: str):
    from google.oauth2.credentials import Credentials

    # Mint base user access token in memory via gcloud (never printed or persisted)
    base_token = subprocess.check_output(
        ["gcloud", "auth", "print-access-token", "--quiet"],
        text=True,
    ).strip()
    if not base_token:
        raise RuntimeError("Unable to obtain base gcloud access token for impersonation.")

    url = f"https://iamcredentials.googleapis.com/v1/projects/-/serviceAccounts/{sa_email}:generateAccessToken"
    body = json.dumps({"scope": [PLAY_SCOPE], "lifetime": "600s"}).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        method="POST",
        headers={
            "Authorization": f"Bearer {base_token}",
            "Content-Type": "application/json",
            "X-Goog-User-Project": project_id,
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            data = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        detail = err.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"IAM impersonation HTTP {err.code}: {detail}") from None
    sa_token = data["accessToken"]
    return Credentials(token=sa_token)


def load_credentials():
    from google.oauth2 import service_account

    impersonate_sa = os.environ.get("GOOGLE_PLAY_IMPERSONATE_SA", "").strip()
    if impersonate_sa:
        project_id = os.environ.get("GOOGLE_PLAY_PROJECT_ID", "gen-lang-client-0472118608").strip()
        return load_impersonated_credentials(impersonate_sa, project_id)

    scopes = [PLAY_SCOPE]
    raw_or_path = (
        os.environ.get("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON")
        or os.environ.get("GOOGLE_APPLICATION_CREDENTIALS")
        or ""
    ).strip()

    if not raw_or_path:
        raise RuntimeError(
            "Set either GOOGLE_PLAY_IMPERSONATE_SA or GOOGLE_PLAY_SERVICE_ACCOUNT_JSON."
        )

    if raw_or_path.startswith("{"):
        info = json.loads(raw_or_path)
        return service_account.Credentials.from_service_account_info(info, scopes=scopes)

    if os.path.isfile(raw_or_path):
        return service_account.Credentials.from_service_account_file(raw_or_path, scopes=scopes)

    raise RuntimeError("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON is neither valid JSON nor an existing file.")


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    aab_path = args.aab_path
    package_name = args.package_name
    track = args.track

    if not os.path.isfile(aab_path):
        print(f"Error: AAB file not found: {aab_path}")
        return 1

    resolved_version_name = extract_version_name(aab_path, args.version_name)

    import google_auth_httplib2
    import httplib2
    from googleapiclient.discovery import build
    from googleapiclient.http import MediaFileUpload

    creds = load_credentials()
    ca_bundle = os.environ.get("SSL_CERT_FILE") or "/etc/ssl/certs/ca-certificates.crt"
    http = httplib2.Http(ca_certs=ca_bundle if os.path.isfile(ca_bundle) else None)
    authed_http = google_auth_httplib2.AuthorizedHttp(creds, http=http)
    service = build("androidpublisher", "v3", http=authed_http)

    edit = service.edits().insert(body={}, packageName=package_name).execute()
    edit_id = edit["id"]
    print(f"Created Play edit: {edit_id} for {package_name}")

    media = MediaFileUpload(aab_path, mimetype="application/octet-stream", resumable=True)
    bundle = service.edits().bundles().upload(
        packageName=package_name,
        editId=edit_id,
        media_body=media,
    ).execute()
    version_code = bundle["versionCode"]
    release_name = format_release_name(resolved_version_name, version_code)
    print(f"Uploaded AAB versionCode={version_code} (release_name='{release_name}')")

    # Draft apps on Play Console require status='draft' on the very first internal release;
    # fall back from 'completed' to 'draft' automatically if Play rejects completed on a draft app.
    try:
        service.edits().tracks().update(
            packageName=package_name,
            editId=edit_id,
            track=track,
            body={
                "track": track,
                "releases": [
                    {
                        "name": release_name,
                        "versionCodes": [str(version_code)],
                        "status": "completed",
                    }
                ],
            },
        ).execute()
        release_status = "completed"
    except Exception as exc:
        if "draft" not in str(exc).lower():
            raise
        service.edits().tracks().update(
            packageName=package_name,
            editId=edit_id,
            track=track,
            body={
                "track": track,
                "releases": [
                    {
                        "name": release_name,
                        "versionCodes": [str(version_code)],
                        "status": "draft",
                    }
                ],
            },
        ).execute()
        release_status = "draft"

    service.edits().commit(packageName=package_name, editId=edit_id).execute()
    print(
        f"Successfully committed {release_name} (status={release_status}) to '{track}' track!"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
