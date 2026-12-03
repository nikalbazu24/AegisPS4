#!/usr/bin/env bash
# Phase 3 Preparation: Audits the exact ARM64/FEXCore delta in zenithblue-oss/shadps4-arm64
# against the latest shadps4-emu/shadPS4 upstream main branch so we can plan a clean rebase
# and surpass Bachata S4 in game compatibility and GPU fixes.
set -euo pipefail

WORK_DIR="${1:-/tmp/aegis-rebase-audit}"
mkdir -p "$WORK_DIR"

if [[ ! -d "$WORK_DIR/shadps4-arm64/.git" ]]; then
  echo "[audit] Cloning zenithblue-oss/shadps4-arm64..."
  git clone --depth=5 https://github.com/zenithblue-oss/shadps4-arm64.git "$WORK_DIR/shadps4-arm64"
fi

cd "$WORK_DIR/shadps4-arm64"
if ! git remote get-url upstream >/dev/null 2>&1; then
  git remote add upstream https://github.com/shadps4-emu/shadPS4.git
fi

echo "[audit] Fetching latest shadps4-emu/shadPS4 upstream/main..."
git fetch --depth=200 upstream main

BASE_COMMIT=$(git rev-parse HEAD~1)
ARM64_COMMIT=$(git rev-parse HEAD)
UPSTREAM_HEAD=$(git rev-parse upstream/main)

echo "================================================================"
echo "  AegisPS4 Phase 3 — Upstream Rebase Audit"
echo "================================================================"
echo "  ARM64 fork base commit : $BASE_COMMIT"
echo "  ARM64 squashed commit  : $ARM64_COMMIT"
echo "  shadPS4 upstream/main  : $UPSTREAM_HEAD"
echo "----------------------------------------------------------------"
echo "  ARM64-specific isolated directories:"
git diff --stat "$BASE_COMMIT..$ARM64_COMMIT" -- src/core/fex src/core/guest_cpu src/platform/bachata runtime/
echo "----------------------------------------------------------------"
echo "  Upstream commits ahead of fork base (last 20):"
git log --oneline -n 20 "$UPSTREAM_HEAD"
echo "================================================================"
