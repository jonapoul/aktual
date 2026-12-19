#!/bin/bash
# Tests for block-dangerous-git.sh. Run it directly: ./.claude/hooks/block-dangerous-git.test.sh
# Each case is "<expected exit code>|<command>", where 2 means blocked. In commands, \n is a newline
# and \t a tab.

HOOK="$(cd "$(dirname "$0")" && pwd)/block-dangerous-git.sh"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

git init -q -b main "$TMP/main"
git init -q -b feature "$TMP/feature"
mkdir "$TMP/nojq"
for tool in bash cat git grep; do ln -s "$(command -v "$tool")" "$TMP/nojq/$tool"; done

FAILED=0

run_case() {
  local cwd=$1 path=$2 want=$3 command got
  command=$(printf '%b' "$4")
  jq -n --arg c "$command" --arg d "$cwd" '{cwd: $d, tool_input: {command: $c}}' >"$TMP/input.json"
  PATH=$path "$HOOK" <"$TMP/input.json" >/dev/null 2>&1
  got=$?
  if [ "$got" != "$want" ]; then
    echo "FAIL (want $want, got $got): $4"
    FAILED=1
  fi
}

run_cases() {
  local cwd=$1 path=$2 want command
  while IFS='|' read -r want command; do
    [ -n "$want" ] && run_case "$cwd" "$path" "$want" "$command"
  done
}

run_cases "$TMP/main" "$PATH" <<'EOF'
2|git merge foo
2|git -C /x merge foo
2|git -c core.x=1 merge foo
2|cd x && git merge foo
0|git merge --abort
0|git merge-base origin/main HEAD
0|git commit -m "mention git merge here"
0|gh pr merge --auto --squash
2|git push origin main --force
2|git push --force origin main
2|git push -uf origin main
2|git push -f origin HEAD:main
2|git push origin +main
2|git push --force-with-lease origin refs/heads/master
2|git push -f
2|git push -f origin HEAD
2|git push --force --all
2|git push -f origin main >/dev/null 2>&1
2|git push -f origin main &>/dev/null
0|git push --force origin 2766-main-menu
0|git push -f origin feature && git checkout main
0|git push origin main
0|git push -u origin feature
2|git reset --hard
2|git reset -q --hard origin/main
2|git reset --hard 2>&1
0|git reset --soft HEAD~1
2|git clean -fd
2|git clean -d -f
2|git clean --force
0|git clean -n -f
0|git clean -fdn
2|git checkout .
2|git checkout -- .
2|git checkout HEAD -- . && echo hi
0|git checkout main
0|git checkout -- foo.kt
2|git restore .
2|git restore --staged --worktree .
0|git restore --staged .
2|(git reset --hard)
2|sleep 1 & git reset --hard
2|echo $(git reset --hard)
2|echo "$(git reset --hard)"
2|echo "`git reset --hard`"
2|FOO=1 git reset --hard
2|sudo git clean -fd
2|git -C ${HOME}/x reset --hard
2|bash -c "git reset --hard"
2|sh -c 'cd x && git clean -fd'
2|bash -lc "git merge foo"
2|eval "git reset --hard"
2|echo a | xargs git reset --hard
2|xargs -0 git clean -fd
2|if true; then git reset --hard; fi
2|for b in a; do git reset --hard; done
2|{ git reset --hard; }
2|! git reset --hard
2|sudo -u root git reset --hard
2|nice -n 10 git clean -fd
2|sudo -u root bash -c "git reset --hard"
2|x=$((1<<2))\ngit reset --hard
2|for ((n = 0; n << 1; n++)); do git reset --hard; done
2|(( x = 1 << 2 )) && git reset --hard
2|echo $( (git reset --hard) )
0|git commit -m "a; git reset --hard"
0|git commit -m 'a | git clean -fd'
0|git commit -m "it's (not) git merge"
0|git status # git reset --hard
0|git commit -F - <<'MSG'\nDon't git reset --hard\n`git checkout -- .`\nMSG
2|git commit -F - <<'MSG'\nDon't\nMSG\ngit reset --hard
0|cat <<-MSG\n\tgit reset --hard\n\tMSG
0|ls -la
0|git status; git log --oneline -1
EOF

run_cases "$TMP/feature" "$PATH" <<EOF
0|git push -f
0|git push -f origin HEAD
2|git -C $TMP/main push -f
EOF

# Without jq only commands that might run git are blocked
run_cases "/home/x/aktual-git-hook" "$TMP/nojq" <<'EOF'
0|sudo apt-get install -y jq
0|ls .git
2|git status
2|cd y && git push
2|echo hi\ngit status
2|/usr/bin/git status
EOF

if [ "$FAILED" = 0 ]; then
  echo "All passed"
else
  exit 1
fi
