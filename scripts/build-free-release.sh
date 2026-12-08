#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
"$ROOT_DIR/scripts/bootstrap.sh"
"$ROOT_DIR/scripts/apply-patches.sh"

cd "$ROOT_DIR/upstream"
./gradlew :app:assembleFreeRelease

OUTPUT_DIR="$ROOT_DIR/upstream/app/build/outputs/apk/free/release"
APK_PATH="$(find "$OUTPUT_DIR" -maxdepth 1 -type f -name '*.apk' -print | sort | head -n 1)"

if [ -z "$APK_PATH" ]; then
  echo "ERROR: Gradle completed but no release APK was found in $OUTPUT_DIR" >&2
  exit 1
fi

echo "Release APK:"
echo "$APK_PATH"
