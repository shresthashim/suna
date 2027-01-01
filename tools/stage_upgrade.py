"""Give a read-only upgrade job short-lived access to one signed GitHub draft APK."""
import argparse
from datetime import datetime, timedelta, timezone
from http.client import HTTPSConnection
import json
import re
import subprocess
from urllib.parse import parse_qs, urlsplit


REPO = "shresthashim/suna"


def gh(*args, data=None):
    return subprocess.run(["gh", *args], input=data, text=True, check=True,
                          stdout=subprocess.PIPE).stdout.strip()


def check_link(link, repo_id, now):
    """Accept only one direct, expiring GitHub asset link for this repository."""
    prefix = f"https://release-assets.githubusercontent.com/github-production-release-asset/{repo_id}/"
    if not link.startswith(prefix) or any(c.isspace() for c in link):
        raise ValueError("Expected a GitHub asset link for this repository")
    times = parse_qs(urlsplit(link).query).get("se", [])
    if len(times) != 1:
        raise ValueError("Missing asset expiry")
    expires = datetime.fromisoformat(times[0].replace("Z", "+00:00"))
    if not expires.tzinfo or not now + timedelta(minutes=5) < expires < now + timedelta(hours=2):
        raise ValueError("Expected a short-lived asset link with time left to start the job")
    return expires


def stage(asset_id, expected):
    if not re.fullmatch(r"[0-9]+", asset_id) or not re.fullmatch(r"[0-9a-f]{64}", expected):
        raise ValueError("Supply a numeric release asset ID and the local APK SHA-256")
    key = f"SUNA_UPGRADE_{asset_id}"
    keys = gh("api", "--paginate", f"repos/{REPO}/actions/secrets", "--jq", ".secrets[].name")
    if key in keys.splitlines():
        raise ValueError(f"Refusing to overwrite {key}")
    repo_id = gh("api", f"repos/{REPO}", "--jq", ".id")
    resource = f"/repos/{REPO}/releases/assets/{asset_id}"
    info = json.loads(gh("api", resource))
    if info["name"] != "suna.apk" or info["digest"] != "sha256:" + expected:
        raise ValueError("Asset name or digest does not match the signed Suna APK")

    # Request just the redirect. Keep the maintainer token on this machine.
    api = HTTPSConnection("api.github.com", timeout=30)
    try:
        api.request("GET", resource, headers={
            "Authorization": "Bearer " + gh("auth", "token", "--hostname", "github.com"),
            "Accept": "application/octet-stream",
            "User-Agent": "Suna-upgrade-check",
        })
        response = api.getresponse()
        if response.status != 302:
            raise ValueError(f"Expected a temporary asset redirect, got HTTP {response.status}")
        link = response.getheader("Location", "")
    finally:
        api.close()
    expires = check_link(link, repo_id, datetime.now(timezone.utc))
    gh("secret", "set", key, "--repo", REPO, data=link)
    print(f"Staged {key} until {expires.isoformat()}. Remove after the jobs finish with")
    print(f"gh secret delete {key} --repo {REPO}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("asset_id")
    parser.add_argument("sha256")
    args = parser.parse_args()
    stage(args.asset_id, args.sha256)
