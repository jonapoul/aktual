#!/usr/bin/env bash
#
# Renders the previews of every module with a PreviewScreenshots test into build/preview-screenshots,
# and optionally compares them against another commit's.
#
# Usage:
#   ./scripts/previewScreenshots.sh                     # Render them all
#   ./scripts/previewScreenshots.sh --base main         # Also render main in a temp worktree, then compare
#   ./scripts/previewScreenshots.sh --baseline-dir DIR  # Compare against images already rendered into DIR
#   ./scripts/previewScreenshots.sh --dry-run           # Just print the gradle command
#
# A comparison writes build/preview-screenshots-diff, holding changes.md and the before/after images
# of each change, or nothing if there are none. Images within the render tolerance count as unchanged.
#

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

OUT="$ROOT/build/preview-screenshots"
DIFF="$ROOT/build/preview-screenshots-diff"
MAX_LISTED=50
# Most a colour channel can differ by and still count as unchanged
TOLERANCE=8

DRY_RUN=false
BASE_REF=""
BASELINE=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run) DRY_RUN=true ;;
    --base) BASE_REF="${2:?--base needs a ref}"; shift ;;
    --baseline-dir) BASELINE="$(realpath "${2:?--baseline-dir needs a directory}")"; shift ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
  shift
done

# Prints the dir of every module in the current dir with a PreviewScreenshots test
modules() {
  git ls-files --cached --others --exclude-standard -- '*/src/desktopTest/**/PreviewScreenshots.kt' |
    while IFS= read -r file; do echo "${file%%/src/desktopTest/*}"; done | sort -u
}

tasks() {
  local module
  modules | while IFS= read -r module; do echo ":${module//\//:}:previewScreenshots"; done
}

# Renders the previews of the checkout in the current dir, then gathers them into the given dir.
# The tasks are cached, so modules without changes come from the build cache instead of rendering
render() {
  local out="$1" tasks module
  mapfile -t tasks < <(tasks)
  if [[ ${#tasks[@]} -eq 0 ]]; then
    echo "No PreviewScreenshots tests found in $PWD" >&2
    return
  fi
  ./gradlew "${tasks[@]}"
  rm -rf "${out:?}"
  mkdir -p "$out"
  # Commits from before the tasks were cached render straight into build/preview-screenshots
  if [[ -d build/preview-screenshots && "$(realpath build/preview-screenshots)" != "$(realpath -m "$out")" ]]; then
    cp -r build/preview-screenshots/. "$out/"
  fi
  while IFS= read -r module; do
    if [[ -d "$module/build/preview-screenshots" ]]; then
      mkdir -p "$out/$module"
      cp -r "$module/build/preview-screenshots/." "$out/$module/"
    fi
  done < <(modules)
}

if [[ "$DRY_RUN" == "true" ]]; then
  echo "./gradlew $(tasks | tr '\n' ' ')"
  exit 0
fi

if [[ -n "$BASE_REF" ]]; then
  BASELINE="$ROOT/build/preview-screenshots-base"
  worktree="$(mktemp -d)"
  trap 'git worktree remove --force "$worktree"' EXIT
  git worktree add --detach "$worktree" "$BASE_REF"
  [[ -f local.properties ]] && cp local.properties "$worktree/"
  echo "Rendering $BASE_REF previews in $worktree"
  (cd "$worktree" && render "$BASELINE")
fi

render "$OUT"

if [[ -z "$BASELINE" ]]; then
  echo "Rendered previews into $OUT"
  exit 0
fi

pngs() { (cd "$1" && find . -name '*.png' | sed 's|^\./||' | sort); }

differing=()
added=()
removed=()
while IFS= read -r f; do
  if [[ ! -f "$BASELINE/$f" ]]; then
    added+=("$f")
  elif ! cmp -s "$BASELINE/$f" "$OUT/$f"; then
    differing+=("$f")
  fi
done < <(pngs "$OUT")

# Images within the render tolerance count as unchanged, and keep the baseline's bytes
declare -A similar=()
if [[ ${#differing[@]} -gt 0 ]]; then
  java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
  while IFS= read -r f; do
    similar["$f"]=1
    cp "$BASELINE/$f" "$OUT/$f"
  done < <(printf '%s\n' "${differing[@]}" |
    "$java" "$ROOT/scripts/lib/ImagesWithinTolerance.java" "$BASELINE" "$OUT" "$TOLERANCE")
fi
changed=()
for f in "${differing[@]}"; do
  [[ -n "${similar[$f]:-}" ]] || changed+=("$f")
done
while IFS= read -r f; do
  [[ -f "$OUT/$f" ]] || removed+=("$f")
done < <(pngs "$BASELINE")

rm -rf "${DIFF:?}"
total=$((${#changed[@]} + ${#added[@]} + ${#removed[@]}))
if [[ $total -eq 0 ]]; then
  echo "No preview changes"
  exit 0
fi

copy() { mkdir -p "$(dirname "$2")" && cp "$1" "$2"; }

for f in "${changed[@]}"; do
  name="$DIFF/changed/${f%.png}"
  copy "$BASELINE/$f" "$name.before.png"
  copy "$OUT/$f" "$name.after.png"
  if command -v compare > /dev/null; then
    compare "$name.before.png" "$name.after.png" "$name.diff.png" 2> /dev/null || true
  fi
done
for f in "${added[@]}"; do copy "$OUT/$f" "$DIFF/added/$f"; done
for f in "${removed[@]}"; do copy "$BASELINE/$f" "$DIFF/removed/$f"; done

# Markdown list of the given files, cut short after MAX_LISTED
list() {
  local title="$1"
  shift
  [[ $# -eq 0 ]] && return
  echo "<details><summary>$title ($#)</summary>"
  echo
  local f
  for f in "${@:1:$MAX_LISTED}"; do echo "- \`${f%.png}\`"; done
  if [[ $# -gt $MAX_LISTED ]]; then echo "- ...and $(($# - MAX_LISTED)) more"; fi
  echo
  echo "</details>"
}

{
  echo "#### :framed_picture: Preview screenshots"
  echo
  echo "${#changed[@]} changed, ${#added[@]} added, ${#removed[@]} removed"
  echo
  list "Changed" "${changed[@]}"
  list "Added" "${added[@]}"
  list "Removed" "${removed[@]}"
} > "$DIFF/changes.md"

cat "$DIFF/changes.md"
echo "Images in $DIFF"
