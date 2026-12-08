#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
UPSTREAM="$ROOT_DIR/upstream"
EXPECTED="a278817552474c47f94abb1c10685209744f95a4"

if [ ! -d "$UPSTREAM/.git" ] && [ ! -f "$UPSTREAM/.git" ]; then
  echo "ERROR: upstream submodule is not initialized." >&2
  echo "Run: git submodule update --init --recursive" >&2
  exit 1
fi

ACTUAL="$(git -C "$UPSTREAM" rev-parse HEAD)"
if [ "$ACTUAL" != "$EXPECTED" ]; then
  echo "ERROR: upstream commit mismatch." >&2
  echo "Expected: $EXPECTED" >&2
  echo "Actual:   $ACTUAL" >&2
  exit 1
fi

for path in "realesrgan/core/MNN" "realesrgan/core/eigen" "realesrgan/android/src/main/assets"; do
  if [ ! -e "$UPSTREAM/$path" ]; then
    echo "ERROR: missing nested dependency: $path" >&2
    exit 1
  fi
done

echo "Upstream baseline verified: $ACTUAL"
