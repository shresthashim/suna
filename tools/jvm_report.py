"""Validate and summarize completed Gradle unit tests for each Suna module."""
from pathlib import Path
from xml.etree import ElementTree

from device_report import gradle_cases

ROOT = Path(__file__).resolve().parents[1]
SUITES = {
    ":core:test": "core/build/test-results/test",
    ":app:testDebugUnitTest": "app/build/test-results/testDebugUnitTest",
}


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
