"""Check the Gradle wrapper and distribution pins before starting the first Gradle process."""
from hashlib import sha256
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
VERSION = "9.6.0"
# https://gradle.org/release-checksums/
JAR = "497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7"
DISTRIBUTION = "bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01"
# The two reviewed launcher scripts are stored with different line endings.
LAUNCHERS = {
    "gradlew": "a5a5c199ba02189ae8c46a334223371a20599d9c298ef65e7540ede4a3f72d59",
    "gradlew.bat": "59328c7a17f673b1a63040bfb380a0c749e5d6df3406f7f18641060314cd9aa1",
}


def verify(root=ROOT):
    for name, expected in LAUNCHERS.items():
        script = (root / name).read_bytes().replace(b"\r\n", b"\n")
        if sha256(script).hexdigest() != expected:
            raise ValueError(f"Review changed launcher {name}")
    folder = root / "gradle/wrapper"
    if sha256((folder / "gradle-wrapper.jar").read_bytes()).hexdigest() != JAR:
        raise ValueError(f"Wrapper JAR differs from the Gradle {VERSION} checksum")
    # The wrapper accepts Java properties syntax, including escapes and overrides.
    # Require the simple reviewed file rather than approximating the Java parser.
    expected = [
        "distributionBase=GRADLE_USER_HOME",
        "distributionPath=wrapper/dists",
        f"distributionSha256Sum={DISTRIBUTION}",
        rf"distributionUrl=https\://services.gradle.org/distributions/gradle-{VERSION}-bin.zip",
        "networkTimeout=120000",
        "retries=2",
        "retryBackOffMs=500",
        "validateDistributionUrl=true",
        "zipStoreBase=GRADLE_USER_HOME",
        "zipStorePath=wrapper/dists",
    ]
    if (folder / "gradle-wrapper.properties").read_text("ascii").splitlines() != expected:
        raise ValueError("Review Gradle distribution URL, checksum and wrapper properties")


if __name__ == "__main__":
    verify()
    print(f"Verified Gradle {VERSION} launchers, wrapper JAR and distribution settings")
