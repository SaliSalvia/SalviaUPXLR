#!/usr/bin/env sh
set -eu
ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
UPSTREAM="$ROOT_DIR/upstream"

if [ ! -d "$UPSTREAM/.git" ] && [ ! -f "$UPSTREAM/.git" ]; then
  echo "ERROR: upstream is not initialized. Run scripts/bootstrap.sh first." >&2
  exit 1
fi

while IFS= read -r patch_name || [ -n "$patch_name" ]; do
  [ -n "$patch_name" ] || continue
  case "$patch_name" in \#*) continue ;; esac
  patch_file="$ROOT_DIR/patches/$patch_name"
  [ -f "$patch_file" ] || { echo "ERROR: missing patch $patch_file" >&2; exit 1; }

  if git -C "$UPSTREAM" apply --reverse --check "$patch_file" >/dev/null 2>&1; then
    echo "Already applied: $patch_name"
    continue
  fi
  git -C "$UPSTREAM" apply --check "$patch_file"
  git -C "$UPSTREAM" apply "$patch_file"
  echo "Applied: $patch_name"
done < "$ROOT_DIR/patches/series"
