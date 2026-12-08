#!/usr/bin/env sh
set -eu
ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
"$ROOT_DIR/scripts/bootstrap.sh"
"$ROOT_DIR/scripts/apply-patches.sh"
cd "$ROOT_DIR/upstream"
./gradlew :app:assembleFreeRelease
echo "APK output:"
echo "$ROOT_DIR/upstream/app/build/outputs/apk/free/release/app-free-release.apk"
