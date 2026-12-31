"""Merge Suna's launch and listening journeys from a single AndroidX collection run."""
import argparse
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
OUTPUTS = ROOT / "benchmark/build/outputs/connected_android_test_additional_output"
DEST = ROOT / "app/src/main/baselineProfiles"


def read_profile(directory, suffix):
    paths = list(directory.rglob(f"*-{suffix}-prof.txt"))
    if len(paths) != 1:
        raise ValueError(f"Expected one {suffix} profile under {directory}, found {paths}")
    rules = []
    for line in paths[0].read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([HSP]*)(Lcom/suna/player/.*)", line)
        if match:
            rules.append(match.groups())
    if not rules:
        raise ValueError(f"No Suna rules in {paths[0]}")
    return rules


def merge_rules(entries):
    flags = {}
    for prefix, descriptor in entries:
        flags.setdefault(descriptor, set()).update(prefix)
    return ["".join(flag for flag in "HSP" if flag in flags[key]) + key
            for key in sorted(flags)]


def verify_apk(path, apk):
    """Check exact ART descriptors against the unminified collection APK."""
    subprocess.run(["profgen", "validate", path], check=True)
    matched = subprocess.check_output(["profgen", "print", "--apk", apk, "--profile", path], text=True)
    expected = set(path.read_text(encoding="utf-8").splitlines())
    missing = expected.difference(matched.splitlines())
    if missing:
        raise ValueError(f"{path.name} has {len(missing)} unmatched rules, including {min(missing)}")


def import_profiles(directory, dest, apk=None):
    startup = read_profile(directory, "startup")
    listen = read_profile(directory, "baseline")
    profiles = {"startup": merge_rules(startup), "baseline": merge_rules(startup + listen)}
    # Check both journeys first. A failed capture should leave the committed pair intact.
    with TemporaryDirectory() as temporary:
        for name, lines in profiles.items():
            path = Path(temporary) / f"{name}-prof.txt"
            path.write_text("\n".join(lines) + "\n", encoding="utf-8")
            if apk is not None:
                verify_apk(path, apk)
        dest.mkdir(parents=True, exist_ok=True)
        for name, lines in profiles.items():
            path = Path(temporary) / f"{name}-prof.txt"
            (dest / path.name).write_bytes(path.read_bytes())
            print(f"{name} · {len(lines)} rules")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", default=OUTPUTS, type=Path)
    parser.add_argument("--apk", type=Path, help="Check exact rule matches in this unminified profile APK")
    args = parser.parse_args()
    try:
        import_profiles(args.directory, DEST, args.apk)
    except ValueError as error:
        raise SystemExit(str(error)) from error
