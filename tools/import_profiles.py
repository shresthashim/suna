"""Merge the two AndroidX profile journeys from a single connected run."""
import argparse
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
outputs = root / "benchmark/build/outputs/connected_android_test_additional_output"
dest = root / "app/src/main/baselineProfiles"


def read_profile(directory, suffix):
    paths = list(directory.rglob(f"*-{suffix}-prof.txt"))
    if len(paths) != 1:
        raise SystemExit(f"Expected one {suffix} profile under {directory}, found {paths}")
    lines = paths[0].read_text(encoding="utf-8").splitlines()
    rules = []
    for line in lines:
        match = re.fullmatch(r"([HSP]*)(Lcom/suna/player/.*)", line)
        if match:
            rules.append(match.groups())
    if not rules:
        raise SystemExit(f"No Suna rules in {paths[0]}")
    return rules


def write_profile(name, entries):
    flags = {}
    for prefix, descriptor in entries:
        flags.setdefault(descriptor, set()).update(prefix)
    lines = ["".join(flag for flag in "HSP" if flag in flags[key]) + key
             for key in sorted(flags)]
    (dest / f"{name}-prof.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"{name} · {len(lines)} rules")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", default=outputs, type=Path)
    args = parser.parse_args()
    startup = read_profile(args.directory, "startup")
    listen = read_profile(args.directory, "baseline")
    write_profile("startup", startup)
    write_profile("baseline", startup + listen)
