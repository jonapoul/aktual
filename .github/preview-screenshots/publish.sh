#!/usr/bin/env bash
#
# Pushes the images in build/preview-screenshots-diff to a branch for the PR, as a single commit
# with no history, then prints the PR comment markdown: changes.md plus tables of the images. The
# branch is force-pushed on every run and deleted when the PR closes.
#
# Usage: .github/preview-screenshots/publish.sh <pr number>
# Needs GH_TOKEN with contents: write, and GITHUB_REPOSITORY.
#

set -euo pipefail

PR="${1:?Usage: $0 <pr number>}"
DIFF="$PWD/build/preview-screenshots-diff"
BRANCH="preview-screenshots/pr-$PR"
SERVER="${GITHUB_SERVER_URL:-https://github.com}"
MAX_ROWS=20
WIDTH=200

repo="$(mktemp -d)"
cp -r "$DIFF/." "$repo/"
rm "$repo/changes.md"

(
  cd "$repo"
  git init -q
  git add -A
  git -c user.name="github-actions[bot]" \
    -c user.email="41898282+github-actions[bot]@users.noreply.github.com" \
    commit -qm "Preview screenshots for #$PR"
  git push -qf "https://x-access-token:$GH_TOKEN@${SERVER#https://}/$GITHUB_REPOSITORY.git" \
    "HEAD:refs/heads/$BRANCH"
)
sha="$(cd "$repo" && git rev-parse HEAD)"

img() { echo "<img src=\"$SERVER/$GITHUB_REPOSITORY/raw/$sha/$1\" width=\"$WIDTH\">"; }

cat "$DIFF/changes.md"

mapfile -t changed < <(cd "$repo" && find changed -name '*.after.png' 2> /dev/null | sort)
mapfile -t added < <(cd "$repo" && find added -name '*.png' 2> /dev/null | sort)
rows=0

if [[ ${#changed[@]} -gt 0 ]]; then
  echo
  echo "| Changed | Before | After | Diff |"
  echo "| --- | --- | --- | --- |"
  for f in "${changed[@]:0:$MAX_ROWS}"; do
    base="${f%.after.png}"
    diff=""
    [[ -f "$repo/$base.diff.png" ]] && diff="$(img "$base.diff.png")"
    echo "| \`${base#changed/}\` | $(img "$base.before.png") | $(img "$f") | $diff |"
    rows=$((rows + 1))
  done
fi

if [[ ${#added[@]} -gt 0 && $rows -lt $MAX_ROWS ]]; then
  echo
  echo "| Added | Image |"
  echo "| --- | --- |"
  for f in "${added[@]:0:$((MAX_ROWS - rows))}"; do
    name="${f#added/}"
    echo "| \`${name%.png}\` | $(img "$f") |"
    rows=$((rows + 1))
  done
fi

total=$((${#changed[@]} + ${#added[@]}))
if [[ $rows -lt $total ]]; then
  echo
  echo "Showing $rows of $total images. The lists above have them all."
fi
