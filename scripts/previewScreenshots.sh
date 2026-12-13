#!/usr/bin/env bash
#
# Regenerates the preview screenshots in each module's screenshots dir, by running previewScreenshots on
# every module with a PreviewScreenshots test.
#
# Usage:
#   ./scripts/previewScreenshots.sh            # Regenerate them all
#   ./scripts/previewScreenshots.sh --dry-run  # Just print the gradle command
#

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

DRY_RUN=false
for arg in "$@"; do
  case "$arg" in
    --dry-run) DRY_RUN=true ;;
    *) echo "Unknown argument: $arg" >&2; exit 1 ;;
  esac
done

tasks=()
while IFS= read -r file; do
  module="${file%%/src/desktopTest/*}"
  tasks+=(":${module//\//:}:previewScreenshots")
done < <(git ls-files --cached --others --exclude-standard -- '*/src/desktopTest/**/PreviewScreenshots.kt' | sort)

if [[ ${#tasks[@]} -eq 0 ]]; then
  echo "No PreviewScreenshots tests found" >&2
  exit 1
fi

# The same task runs once per module, so drop duplicates from modules with several test files
mapfile -t tasks < <(printf '%s\n' "${tasks[@]}" | sort -u)

if [[ "$DRY_RUN" == "true" ]]; then
  echo "./gradlew ${tasks[*]}"
else
  ./gradlew "${tasks[@]}"
fi
