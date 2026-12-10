#!/usr/bin/env bash
#
# Regenerates the README screenshots in docs/img, by running readmeScreenshots on every module with a
# ReadmeScreenshots test.
#
# Usage:
#   ./scripts/readmeScreenshots.sh            # Regenerate them all
#   ./scripts/readmeScreenshots.sh --dry-run  # Just print the gradle command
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
  tasks+=(":${module//\//:}:readmeScreenshots")
done < <(git ls-files --cached --others --exclude-standard -- '*/src/desktopTest/**/ReadmeScreenshots.kt' | sort)

if [[ ${#tasks[@]} -eq 0 ]]; then
  echo "No ReadmeScreenshots tests found" >&2
  exit 1
fi

# The same task runs once per module, so drop duplicates from modules with several test files
mapfile -t tasks < <(printf '%s\n' "${tasks[@]}" | sort -u)

if [[ "$DRY_RUN" == "true" ]]; then
  echo "./gradlew ${tasks[*]}"
else
  ./gradlew "${tasks[@]}"
fi
