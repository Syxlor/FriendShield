#!/usr/bin/env python3
"""Publish FriendShield release JARs to Modrinth via Modrinth API v2.

Usage:
  export MODRINTH_TOKEN="mrp_..."        # or $env:MODRINTH_TOKEN = "mrp_..." in PowerShell
  python3 scripts/publish_modrinth.py
  python3 scripts/publish_modrinth.py --dry-run
  python3 scripts/publish_modrinth.py --mc 1.21.11 --version-type beta
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

API_BASE = "https://api.modrinth.com/v2"
FABRIC_API_PROJECT_ID = "P7dR8mSH"
MOD_MENU_PROJECT_ID = "mOgUt4GM"
FEATURED_MC_VERSIONS = {"26.4", "26.3", "1.21.11"}


def read_properties(path: Path) -> dict[str, str]:
    props: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        props[k.strip()] = v.strip()
    return props


def version_sort_key(mc_ver: str) -> tuple[int, ...]:
    parts: list[int] = []
    for seg in mc_ver.split("."):
        try:
            parts.append(int(seg))
        except ValueError:
            parts.append(0)
    while len(parts) < 4:
        parts.append(0)
    return tuple(parts)


def encode_multipart(data_json: str, file_field: str, file_path: Path) -> tuple[bytes, str]:
    boundary = f"----FriendShieldBoundary{uuid.uuid4().hex}"
    crlf = b"\r\n"
    chunks: list[bytes] = []

    chunks.append(f"--{boundary}".encode("utf-8"))
    chunks.append(crlf)
    chunks.append(b'Content-Disposition: form-data; name="data"')
    chunks.append(crlf)
    chunks.append(b"Content-Type: application/json; charset=utf-8")
    chunks.append(crlf + crlf)
    chunks.append(data_json.encode("utf-8"))
    chunks.append(crlf)

    file_bytes = file_path.read_bytes()
    chunks.append(f"--{boundary}".encode("utf-8"))
    chunks.append(crlf)
    chunks.append(
        f'Content-Disposition: form-data; name="{file_field}"; filename="{file_path.name}"'.encode("utf-8")
    )
    chunks.append(crlf)
    chunks.append(b"Content-Type: application/java-archive")
    chunks.append(crlf + crlf)
    chunks.append(file_bytes)
    chunks.append(crlf)

    chunks.append(f"--{boundary}--".encode("utf-8"))
    chunks.append(crlf)

    content_type = f"multipart/form-data; boundary={boundary}"
    return b"".join(chunks), content_type


def api_request(
    method: str,
    url: str,
    token: str,
    user_agent: str,
    body: bytes | None = None,
    content_type: str | None = None,
) -> tuple[int, dict | list | str, dict[str, str]]:
    headers = {
        "Authorization": token,
        "User-Agent": user_agent,
    }
    if content_type:
        headers["Content-Type"] = content_type

    for attempt in range(4):
        req = urllib.request.Request(url, data=body, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                resp_headers = {k.lower(): v for k, v in resp.headers.items()}
                raw = resp.read().decode("utf-8", errors="replace")
                parsed = json.loads(raw) if raw.strip().startswith(("{", "[")) else raw
                maybe_respect_ratelimit(resp_headers)
                return resp.status, parsed, resp_headers
        except urllib.error.HTTPError as err:
            resp_headers = {k.lower(): v for k, v in err.headers.items()} if err.headers else {}
            raw = err.read().decode("utf-8", errors="replace") if err.fp else str(err)
            if err.code == 429 and attempt < 3:
                wait_s = int(resp_headers.get("x-ratelimit-reset", "5")) + 1
                print(f"[rate-limit] HTTP 429; sleeping {wait_s}s before retry...")
                time.sleep(wait_s)
                continue
            raise RuntimeError(f"HTTP {err.code} from {url}: {raw}") from err
    raise RuntimeError(f"Exhausted retries calling {url}")


def maybe_respect_ratelimit(headers: dict[str, str]) -> None:
    rem = headers.get("x-ratelimit-remaining")
    reset = headers.get("x-ratelimit-reset")
    if rem is not None and rem.isdigit() and int(rem) <= 2:
        wait_s = int(reset) + 1 if (reset and reset.isdigit()) else 2
        print(f"[rate-limit] {rem} requests remaining; sleeping {wait_s}s...")
        time.sleep(wait_s)


def load_changelog(repo_root: Path) -> str:
    changelog_path = repo_root / "CHANGELOG.md"
    if changelog_path.is_file():
        return changelog_path.read_text(encoding="utf-8").strip()
    return "See https://github.com/Syxlor/FriendShield for release notes."


def main() -> int:
    parser = argparse.ArgumentParser(description="Upload FriendShield JARs to Modrinth")
    parser.add_argument("--project", default=os.environ.get("MODRINTH_PROJECT_ID", "friendshield"),
                        help="Modrinth project slug or ID (default: friendshield)")
    parser.add_argument("--version-type", choices=("release", "beta", "alpha"),
                        default=os.environ.get("MODRINTH_VERSION_TYPE", "release"),
                        help="Modrinth release channel")
    parser.add_argument("--status", choices=("listed", "unlisted", "draft"),
                        default=os.environ.get("MODRINTH_VERSION_STATUS", "listed"),
                        help="Version status after upload (default: listed)")
    parser.add_argument("--mc", action="append", default=[],
                        help="Specific Minecraft version(s) to upload (default: all in versions/)")
    parser.add_argument("--jars-dir", default="",
                        help="Optional directory containing release JARs (checks flat and mc-<ver>/ subdirs)")
    parser.add_argument("--dry-run", action="store_true",
                        help="Validate JARs and print planned uploads without calling Modrinth")
    parser.add_argument("--update-icon", action="store_true",
                        help="Attempt to update the Modrinth project icon from assets/friendshield/icon.png")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    gradle_props = read_properties(repo_root / "gradle.properties")
    mod_version = gradle_props["mod_version"]
    archives_base = gradle_props["archives_base_name"]
    user_agent = f"Syxlor/FriendShield/{mod_version} (https://github.com/Syxlor/FriendShield)"
    changelog = load_changelog(repo_root)

    version_files = sorted((repo_root / "versions").glob("*.properties"))
    search_root = Path(args.jars_dir) if args.jars_dir else (repo_root / "releases")
    targets: list[tuple[str, Path]] = []
    filter_set = set(args.mc)
    for vf in version_files:
        props = read_properties(vf)
        mc = props["minecraft_version"]
        if filter_set and mc not in filter_set:
            continue
        jar_name = f"{archives_base}-{mod_version}+mc{mc}.jar"
        nested_path = search_root / f"mc-{mc}" / jar_name
        flat_path = search_root / jar_name
        jar_path = nested_path if nested_path.is_file() else flat_path
        if not jar_path.is_file():
            raise FileNotFoundError(f"Missing release JAR for MC {mc}: tried {nested_path} and {flat_path}")
        targets.append((mc, jar_path))

    if not targets:
        raise RuntimeError("No matching targets found.")

    # Upload oldest first so the newest versions appear at the top of Modrinth's version feed
    targets.sort(key=lambda item: version_sort_key(item[0]))

    if args.dry_run:
        print(f"[dry-run] Project={args.project} | Targets={len(targets)} | Channel={args.version_type}")
        for mc, jar_path in targets:
            ver_num = f"{mod_version}+mc{mc}"
            feat = mc in FEATURED_MC_VERSIONS
            print(f"  - {ver_num} (MC {mc}, featured={feat}) -> {jar_path.name} ({jar_path.stat().st_size} bytes)")
        return 0

    token = os.environ.get("MODRINTH_TOKEN", "").strip()
    if not token:
        print(
            "ERROR: MODRINTH_TOKEN environment variable is not set.\n"
            "Create a Personal Access Token with CREATE_VERSION scope at https://modrinth.com/settings/pats\n"
            "and set MODRINTH_TOKEN in GitHub Repository Secrets or your shell environment.",
            file=sys.stderr,
        )
        return 1

    _, project_obj, _ = api_request("GET", f"{API_BASE}/project/{args.project}", token, user_agent)
    if not isinstance(project_obj, dict) or "id" not in project_obj:
        raise RuntimeError(f"Unexpected project response for {args.project}: {project_obj}")
    project_id = project_obj["id"]
    print(f"Resolved Modrinth project '{args.project}' -> id={project_id} (title={project_obj.get('title')})")

    if args.update_icon:
        icon_path = repo_root / "adapters" / "shared-resources" / "main" / "assets" / "friendshield" / "icon.png"
        if icon_path.is_file() and icon_path.stat().st_size <= 256 * 1024:
            try:
                api_request(
                    "PATCH",
                    f"{API_BASE}/project/{project_id}/icon?ext=png",
                    token,
                    user_agent,
                    body=icon_path.read_bytes(),
                    content_type="image/png",
                )
                print(f"Updated Modrinth project icon from {icon_path.name}")
            except RuntimeError as err:
                print(f"[warn] Could not update Modrinth project icon (token may lack PROJECT_WRITE scope): {err}")

    _, existing_versions, _ = api_request("GET", f"{API_BASE}/project/{project_id}/version", token, user_agent)
    existing_numbers = {
        v.get("version_number") for v in existing_versions if isinstance(v, dict)
    } if isinstance(existing_versions, list) else set()

    uploaded = 0
    skipped = 0
    for mc, jar_path in targets:
        version_number = f"{mod_version}+mc{mc}"
        if version_number in existing_numbers:
            print(f"[skip] {version_number} already exists on Modrinth")
            skipped += 1
            continue

        payload = {
            "project_id": project_id,
            "name": f"FriendShield {mod_version} (MC {mc})",
            "version_number": version_number,
            "changelog": changelog,
            "dependencies": [
                {"project_id": FABRIC_API_PROJECT_ID, "dependency_type": "required"},
                {"project_id": MOD_MENU_PROJECT_ID, "dependency_type": "optional"},
            ],
            "game_versions": [mc],
            "version_type": args.version_type,
            "loaders": ["fabric"],
            "featured": mc in FEATURED_MC_VERSIONS,
            "status": args.status,
            "file_parts": ["file"],
            "primary_file": "file",
        }

        body, content_type = encode_multipart(json.dumps(payload), "file", jar_path)
        print(f"[upload] {version_number} ({jar_path.name})...")
        _, created, _ = api_request(
            "POST", f"{API_BASE}/version", token, user_agent, body=body, content_type=content_type
        )
        ver_id = created.get("id") if isinstance(created, dict) else "?"
        print(f"  -> created version id={ver_id}")
        uploaded += 1
        time.sleep(0.35)

    print(f"Done. Uploaded={uploaded}, Skipped(already existing)={skipped}, Total={len(targets)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
