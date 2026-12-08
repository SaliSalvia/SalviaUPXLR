#!/usr/bin/env sh
set -eu
ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT_DIR"
git submodule sync --recursive
git submodule update --init --recursive
"$ROOT_DIR/scripts/verify-upstream.sh"
