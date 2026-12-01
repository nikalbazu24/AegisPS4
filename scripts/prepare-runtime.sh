#!/usr/bin/env bash
# Stages runtime.zip and extracts host/ld-linux-aarch64.so.1 into Android jniLibs
# so Android allows execve() from nativeLibraryDir (extractNativeLibs="true").
set -euo pipefail

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <path-to-runtime.zip>" >&2
  exit 1
fi

SCRIPT_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
REPO_ROOT=$(cd -- "$SCRIPT_DIR/.." && pwd -P)
RUNTIME_ZIP="$1"

if [[ ! -f "$RUNTIME_ZIP" ]]; then
  echo "ERROR: runtime archive not found at $RUNTIME_ZIP" >&2
  exit 1
fi

ASSETS_DIR="$REPO_ROOT/android/app/src/main/assets/runtime"
JNILIBS_DIR="$REPO_ROOT/android/app/src/main/jniLibs/arm64-v8a"

mkdir -p "$ASSETS_DIR" "$JNILIBS_DIR"

echo "[prepare-runtime] Copying runtime archive to $ASSETS_DIR/runtime.zip"
cp -f "$RUNTIME_ZIP" "$ASSETS_DIR/runtime.zip"

echo "[prepare-runtime] Extracting host/ld-linux-aarch64.so.1 -> libaegis_host_loader.so"
unzip -p "$RUNTIME_ZIP" host/ld-linux-aarch64.so.1 > "$JNILIBS_DIR/libaegis_host_loader.so"
chmod 755 "$JNILIBS_DIR/libaegis_host_loader.so"

sha256sum "$ASSETS_DIR/runtime.zip" "$JNILIBS_DIR/libaegis_host_loader.so" > "$ASSETS_DIR/runtime.sha256"
echo "[prepare-runtime] Done:"
cat "$ASSETS_DIR/runtime.sha256"
