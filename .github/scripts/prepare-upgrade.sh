#!/usr/bin/env bash
set -euo pipefail

[[ "$CANDIDATE_ID" =~ ^[0-9]+$ && "$CANDIDATE_SHA256" =~ ^[a-f0-9]{64}$ ]] || {
  echo '::error::Supply a numeric release asset ID and the expected APK SHA-256.'
  exit 1
}
if [[ ! "$CANDIDATE_REVISION" =~ ^[a-f0-9]{40}$ ]] ||
  ! git merge-base --is-ancestor "$CANDIDATE_REVISION" "$GITHUB_SHA" ||
  ! git diff --quiet "$CANDIDATE_REVISION" "$GITHUB_SHA" -- app core benchmark gradle gradlew gradlew.bat \
    gradle.properties build.gradle.kts settings.gradle.kts; then
  echo '::error::The signed revision must be an ancestor with identical app and build inputs.'
  exit 1
fi
baseline="$RUNNER_TEMP/installed.apk"
candidate="$RUNNER_TEMP/candidate.apk"
curl --fail --location --silent --show-error --retry 3 --proto '=https' \
  https://github.com/shresthashim/suna/releases/download/v1.3.0/suna.apk -o "$baseline"
echo "7c797a95cca059ac5b6889b0c9e5ff5dc4f84ab2ff578b1405df79124e56095e  $baseline" | sha256sum --check
if [[ -n "${DRAFT_URL:-}" ]]; then
  # The Actions token cannot read drafts. Accept only this repo's expiring asset link.
  [[ "$DRAFT_URL" == "https://release-assets.githubusercontent.com/github-production-release-asset/$GITHUB_REPOSITORY_ID/"* ]] || {
    echo '::error::Expected a GitHub release asset for this repository.'
    exit 1
  }
  curl --fail --silent --proto '=https' --retry 2 --max-time 120 --output "$candidate" -- "$DRAFT_URL" || {
    echo '::error::Draft download failed. Check the temporary link and its expiry.'
    exit 1
  }
  unset DRAFT_URL
else
  gh api -H 'Accept: application/octet-stream' \
    "repos/$GITHUB_REPOSITORY/releases/assets/$CANDIDATE_ID" > "$candidate"
fi
echo "$CANDIDATE_SHA256  $candidate" | sha256sum --check
version=$(sed -n 's/^ *versionName = "\([0-9.]*\)"$/\1/p' app/build.gradle.kts)
code=$(sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p' app/build.gradle.kts)
python3 tools/verify_github.py "$candidate" --version "$version" --code "$code" --revision "$CANDIDATE_REVISION"
echo "CANDIDATE_VERSION=$version" >> "$GITHUB_ENV"
echo "CANDIDATE_CODE=$code" >> "$GITHUB_ENV"
