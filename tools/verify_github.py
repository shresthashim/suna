"""Verify a Suna GitHub APK, including the Android 8 fallback and Android 9+ key rotation."""
import argparse
import hashlib
from pathlib import Path
import re
import zipfile

from verify_artifacts import check, check_manifest, run, verify_archive


# Public certificate fingerprints. No keystore or signing credentials are needed.
LEGACY = "efe479887e6d78720352d4563184fed9a4676dab50f5d9f2428c12908c6b99d2"
RELEASE = "0972f6708c22c20996f7ec55d881639b34a82ff0f2f6731c2f6ff348be528963"


def check_version(name, code, expected, expected_code):
    check(re.fullmatch(r"\d+\.\d+\.\d+", name), "Expected a stable version name")
    check(name == expected and code == str(expected_code) and expected_code >= 4,
          "Unexpected GitHub APK version or version code")


def check_signer(output, api):
    scheme, expected = (2, LEGACY) if api < 28 else (3, RELEASE)
    check(f"Verified using v{scheme} scheme (APK Signature Scheme v{scheme}): true" in output,
          f"Missing v{scheme} signature for API {api}")
    digests = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$", output, re.M)
    check([value.lower() for value in digests] == [expected], f"Unexpected signer for API {api}")


def check_lineage(output):
    digests = re.findall(r"^Signer #\d+ in lineage certificate SHA-256 digest: ([a-fA-F0-9]{64})$", output, re.M)
    check([value.lower() for value in digests] == [LEGACY, RELEASE], "Unexpected signing lineage")
    first = output.partition("Signer #2 in lineage")[0]
    values = re.findall(r"^Has (.*?) capability\s*:\s*(true|false)$", first, re.M)
    # Android must recognize the previous owner of AndroidX's signature-only receiver permission.
    check(dict(values) == {"installed data": "true", "shared UID": "false", "permission": "true",
                           "rollback": "false", "auth": "false"}, "Review legacy signer capabilities")


def check_revision(data, revision):
    check(re.fullmatch("[a-f0-9]{40}", revision), "Supply a full Git commit")
    found = re.findall(r'^\s*revision: "([a-f0-9]{40})"$', data, re.M)
    check(found == [revision], "APK revision differs from the release commit")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--version", required=True)
    parser.add_argument("--code", type=int, required=True)
    parser.add_argument("--revision", required=True)
    parser.add_argument("--checksums", type=Path)
    args = parser.parse_args()
    apk = args.apk
    if args.checksums:
        expected = hashlib.sha256(apk.read_bytes()).hexdigest() + "  suna.apk\n"
        check(args.checksums.read_text(encoding="ascii") == expected, "Unexpected SHA256SUMS")
    version = check_manifest(run("apkanalyzer", "manifest", "print", apk), False)
    check_version(*version, args.version, args.code)
    run("zipalign", "-c", "-P", 16, 4, apk)
    verify_archive(apk, resolver=args.code >= 6)
    with zipfile.ZipFile(apk) as archive:
        check_revision(archive.read("META-INF/version-control-info.textproto").decode(), args.revision)
    # Ask the platform verifier to emulate individual Android APIs, including both sides of rotation.
    for api in range(26, 38):
        info = run("apksigner", "verify", "--min-sdk-version", api, "--max-sdk-version", api,
                   "--verbose", "--print-certs", apk)
        check_signer(info, api)
    check_lineage(run("apksigner", "lineage", "--in", apk, "--print-certs", "-v"))
    print(f"Verified Suna {args.version} ({args.code}) on API levels 26–37, revision {args.revision}")


if __name__ == "__main__":
    main()
