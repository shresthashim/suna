"""List every Maven coordinate in AGP's release SDK report with its declared license."""
import csv
import os
from pathlib import Path
import re
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
AGP = ROOT / "app/build/outputs/sdk-dependencies/release/sdkDependencies.txt"
CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
POM = re.compile(r'groupId: "([^"]+)"\s*artifactId: "([^"]+)"\s*version: "([^"]+)"')
APACHE = {"The Apache Software License, Version 2.0", "The Apache License, Version 2.0",
          "Apache License, Version 2.0", "Apache-2.0"}


def license_for(group, artifact, version, depth=0):
    path = CACHE / group / artifact / version
    files = list(path.glob("*/*.pom"))
    if len(files) != 1 or depth > 5:
        raise SystemExit(f"Review Maven metadata for {group}:{artifact}:{version}")
    tree = ElementTree.parse(files[0])
    names = [node.text for node in tree.findall("{*}licenses/{*}license/{*}name")]
    if group == "com.chaquo.python.runtime" and names == ["MIT License"]:
        return "MIT"
    if not names and tree.find("{*}parent") is not None:
        parent = [tree.findtext("{*}parent/{*}" + tag) for tag in ("groupId", "artifactId", "version")]
        return license_for(*parent, depth=depth+1)
    if len(names) != 1 or (names[0] not in APACHE and names[0] != "BSD-3-Clause"):
        raise SystemExit(f"Review {group}:{artifact}:{version} with licenses {names}")
    return "Apache-2.0" if names[0] in APACHE else names[0]


if __name__ == "__main__":
    dependencies = sorted(set(POM.findall(AGP.read_text(encoding="utf-8"))))
    if not dependencies:
        raise SystemExit("Build the release and inspect sdkDependencies.txt before importing.")
    rows = [(*entry, license_for(*entry)) for entry in dependencies]
    with (ROOT / "docs/dependencies.csv").open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(("Group", "Module", "Version", "Declared license"))
        writer.writerows(rows)
    print(f"Recorded {len(rows)} release coordinates")
