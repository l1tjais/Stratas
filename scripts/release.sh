#!/usr/bin/env bash
# Builds a signed Stratas APK and publishes it as a GitHub release.
# Phones running Stratas find the release and update themselves.
#
# Before running: write the plain-English notes for this version in
# app/src/main/assets/whats_new.md, commit, and push to main.
set -euo pipefail

REPO="l1tjais/stratas"
SIGNING_DIR="${SIGNING_DIR:-/mnt/project-files/stratas-signing}"
cd "$(dirname "$0")/.."

if [[ -n "$(git status --porcelain)" ]]; then echo "Commit your changes first." >&2; exit 1; fi
git fetch -q origin main
if [[ "$(git rev-parse HEAD)" != "$(git rev-parse origin/main)" ]]; then
  echo "Push main first (local main must match origin/main)." >&2; exit 1
fi

BUILD_NUMBER=$(git rev-list --count HEAD)
APP_VERSION=$(grep '^appVersion=' gradle.properties | cut -d= -f2)
VERSION="$APP_VERSION.$BUILD_NUMBER"
TAG="v$VERSION"

set -a; source "$SIGNING_DIR/signing.env"; set +a
export KEYSTORE_FILE="$SIGNING_DIR/stratas-release.jks" BUILD_NUMBER

./gradlew --no-daemon -q clean assembleRelease
APK_SRC=app/build/outputs/apk/release/app-release.apk
APK="app/build/outputs/apk/release/Stratas-$VERSION.apk"
cp "$APK_SRC" "$APK"
BT=$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/build-tools/* | sort -V | tail -1)
java -jar "$BT/lib/apksigner.jar" verify "$APK"

RELEASE_ID=$(gh api "repos/$REPO/releases" \
  -f tag_name="$TAG" -f target_commitish="$(git rev-parse HEAD)" \
  -f name="Stratas $VERSION" -F body=@app/src/main/assets/whats_new.md \
  -F make_latest=true -q .id)

gh api -X POST "https://uploads.github.com/repos/$REPO/releases/$RELEASE_ID/assets?name=Stratas-$VERSION.apk" \
  -H "Content-Type: application/vnd.android.package-archive" --input "$APK" -q .browser_download_url

echo "Published $TAG"
