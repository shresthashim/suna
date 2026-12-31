"""Read Gradle JUnit XML for host or device tests. As a command, summarize both JVM suites."""
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
SUITES = {
    ":core:test": "core/build/test-results/test",
    ":app:testDebugUnitTest": "app/build/test-results/testDebugUnitTest",
}


def gradle_cases(xml):
    cases = []
    for case in xml.iter("testcase"):
        name, owner = case.get("name"), case.get("classname")
        if not name or not owner:
            raise ValueError("Missing test name or class")
        cases.append(f"{name}({owner})")
    if xml.get("tests") != str(len(cases)):
        raise ValueError("Incorrect XML test count")
    for key in ("failures", "errors", "skipped"):
        if xml.get(key) != "0":
            raise ValueError(f"Nonzero or missing {key} count")
    if any(xml.find(".//" + tag) is not None for tag in ("failure", "error", "skipped")):
        raise ValueError("Unsuccessful case")
    return cases


def count_tests(folder):
    cases = []
    for report in sorted(folder.glob("TEST-*.xml")):
        try:
            cases.extend(gradle_cases(ElementTree.parse(report).getroot()))
        except (ValueError, ElementTree.ParseError) as error:
            raise ValueError(f"{report.name} · {error}") from error
    if not cases:
        raise ValueError(f"No JVM tests reported in {folder}")
    if len(cases) != len(set(cases)):
        raise ValueError(f"Duplicate JVM test results in {folder}")
    return len(cases)


def main():
    results = {task: count_tests(ROOT / name) for task, name in SUITES.items()}
    print("## JVM tests\n")
    print("| Gradle task | Passed |\n| --- | ---: |")
    for task, total in results.items():
        print(f"| `{task}` | {total} |")
    print(f"| **Total** | **{sum(results.values())}** |")


if __name__ == "__main__":
    main()
