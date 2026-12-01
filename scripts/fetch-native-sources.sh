#!/usr/bin/env bash
# Fetches pinned upstream native host components (LGPL-2.1 / BSD-2-Clause)
# for Phase 1 NDK builds: bachata-xserver, vortek (bachata-server), and libadrenotools.
set -euo pipefail

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
REPO_ROOT=$(cd -- "$SCRIPT_DIR/.." && pwd -P)
DEPS_DIR="$REPO_ROOT/android/native-deps"

mkdir -p "$DEPS_DIR"

clone_pinned() {
  local name=$1
  local url=$2
  local ref=$3
  local dest="$DEPS_DIR/$name"

  if [[ -d "$dest/.git" ]]; then
    echo "[fetch-native] Updating $name -> $ref"
    git -C "$dest" fetch --depth=1 origin "$ref"
    git -C "$dest" checkout FETCH_HEAD
  else
    echo "[fetch-native] Cloning $name ($ref)"
    git clone --depth=1 "$url" "$dest"
    git -C "$dest" fetch --depth=1 origin "$ref"
    git -C "$dest" checkout FETCH_HEAD
  fi
}

clone_pinned "bachata-xserver" "https://github.com/JICA98/bachata-xserver.git" "80e65f396e20efe819e499be225b94c445bfda34"
clone_pinned "vortek-server"   "https://github.com/JICA98/vortek.git"          "df8183df5c2b024f116a5f796a9e4147aa696cd0"
clone_pinned "libadrenotools"  "https://github.com/JICA98/libadrenotools.git"  "7db3328e8d5e4762bcdf91c0279d32a52223899e"

git -C "$DEPS_DIR/libadrenotools" submodule update --init --recursive

echo "[fetch-native] All Phase 1 native host sources staged in $DEPS_DIR"
