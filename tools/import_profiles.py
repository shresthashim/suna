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
    return read_rules(paths[0])


def read_rules(path):
    rules = []
    for line in path.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([HSP]*)(Lcom/suna/player/.*)", line)
        if match:
            rules.append(match.groups())
    if not rules:
        raise ValueError(f"No Suna rules in {path}")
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


def check_profiles(directory, apk=None):
    """Inspect a downloaded or committed pair without changing it."""
    profiles = {}
    for name in ("startup", "baseline"):
        path = directory / f"{name}-prof.txt"
        if not path.is_file():
            raise ValueError(f"Missing {path}")
        rules = read_rules(path)
        if merge_rules(rules) != path.read_text(encoding="utf-8").splitlines():
            raise ValueError(f"Expected sorted, unique Suna rules in {path.name}")
        if apk is not None:
            verify_apk(path, apk)
        profiles[name] = rules
    if merge_rules(profiles["startup"] + profiles["baseline"]) != merge_rules(profiles["baseline"]):
        raise ValueError("Baseline profile is missing startup rules or flags")
    return {name: len(rules) for name, rules in profiles.items()}


def import_profiles(directory, dest, apk=None):
    startup = read_profile(directory, "startup")
    listen = read_profile(directory, "baseline")
    profiles = {"startup": merge_rules(startup), "baseline": merge_rules(startup + listen)}
    # Check both journeys first. A failed capture should leave the committed pair intact.
    with TemporaryDirectory() as temporary:
        for name, lines in profiles.items():
            path = Path(temporary) / f"{name}-prof.txt"
            path.write_text("\n".join(lines) + "\n", encoding="utf-8")
        check_profiles(Path(temporary), apk)
        dest.mkdir(parents=True, exist_ok=True)
        for name, lines in profiles.items():
            path = Path(temporary) / f"{name}-prof.txt"
            (dest / path.name).write_bytes(path.read_bytes())
            print(f"{name} · {len(lines)} rules")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path)
    parser.add_argument("--check", action="store_true", help="Inspect a merged pair without writing files")
    parser.add_argument("--apk", type=Path, help="Check exact rule matches in this unminified profile APK")
    args = parser.parse_args()
    try:
        if args.check:
            for name, total in check_profiles(args.directory or DEST, args.apk).items():
                print(f"{name} · {total} rules checked")
        else:
            import_profiles(args.directory or OUTPUTS, DEST, args.apk)
    except ValueError as error:
        raise SystemExit(str(error)) from error
