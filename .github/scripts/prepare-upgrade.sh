#!/usr/bin/env bash
set -euo pipefail

[[ "$CANDIDATE_ID" =~ ^[0-9]+$ && "$CANDIDATE_SHA256" =~ ^[a-f0-9]{64}$ ]] || {
  echo '::error::Supply a numeric release asset ID and the expected APK SHA-256.'
  exit 1
}
baseline="$RUNNER_TEMP/installed.apk"
candidate="$RUNNER_TEMP/candidate.apk"
curl --fail --location --silent --show-error --retry 3 --proto '=https' \
  https://github.com/shresthashim/suna/releases/download/v1.0.0/suna.apk -o "$baseline"
echo "eb9bb9735f185fa6039e0cec36300b49d74943051ebfd97a7a407f2a0317cfb0  $baseline" | sha256sum --check
gh api -H 'Accept: application/octet-stream' \
  "repos/$GITHUB_REPOSITORY/releases/assets/$CANDIDATE_ID" > "$candidate"
echo "$CANDIDATE_SHA256  $candidate" | sha256sum --check
version=$(sed -n 's/^ *versionName = "\([0-9.]*\)"$/\1/p' app/build.gradle.kts)
code=$(sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p' app/build.gradle.kts)
python3 tools/verify_github.py "$candidate" --version "$version" --code "$code" --revision "$GITHUB_SHA"
echo "CANDIDATE_VERSION=$version" >> "$GITHUB_ENV"
echo "CANDIDATE_CODE=$code" >> "$GITHUB_ENV"
