#!/bin/bash
# Block destructive git commands that are hard or impossible to reverse.
# Splits the command into simple commands, then checks each git subcommand and its flags.

set -f

INPUT=$(cat)

# Without jq, only block commands that might run git, so installing jq still works
if ! command -v jq >/dev/null 2>&1; then
  if grep -qE '(^|[^[:alnum:]_.-]|\\n)git([[:space:]]|$)' <<<"$INPUT"; then
    echo "Blocked: jq is not installed, so block-dangerous-git.sh can't check this git command. Install jq first." >&2
    exit 2
  fi
  exit 0
fi

COMMAND=$(jq -r '.tool_input.command // empty' <<<"$INPUT")
CWD=$(jq -r '.cwd // empty' <<<"$INPUT")
GIT_DIR_ARG=""

if [ -z "$COMMAND" ]; then
  exit 0
fi

block() {
  echo "Blocked: $1" >&2
  exit 2
}

# True if a short flag cluster like -f or -uf contains the given letter
has_short_flag() {
  [[ $1 =~ ^-[a-zA-Z]*$2[a-zA-Z]*$ ]]
}

current_branch() {
  git -C "${GIT_DIR_ARG:-${CWD:-.}}" symbolic-ref --short HEAD 2>/dev/null
}

# Prints the branch a push refspec writes to, e.g. "+HEAD:refs/heads/main" -> "main"
refspec_dest() {
  local dest=${1#+}
  dest=${dest##*:}
  dest=${dest#refs/heads/}
  if [[ $dest == HEAD ]]; then
    current_branch
  else
    echo "$dest"
  fi
}

is_main() {
  [[ $1 == main || $1 == master ]]
}

check_push() {
  local force=false all=false refspecs=() positional=0 arg
  for arg in "$@"; do
    case $arg in
      --force | --force-with-lease*) force=true ;;
      --all | --mirror) all=true ;;
      --*) ;;
      -*) has_short_flag "$arg" f && force=true ;;
      *)
        # The first positional argument is the remote
        positional=$((positional + 1))
        if [ "$positional" -gt 1 ]; then
          refspecs+=("$arg")
          if [[ $arg == +* ]] && is_main "$(refspec_dest "$arg")"; then
            block "force push to main is not allowed."
          fi
        fi
        ;;
    esac
  done

  $force || return 0
  $all && block "force push of all branches is not allowed."

  if [ ${#refspecs[@]} -eq 0 ]; then
    is_main "$(current_branch)" && block "force push to main is not allowed."
    return 0
  fi

  for arg in "${refspecs[@]}"; do
    is_main "$(refspec_dest "$arg")" && block "force push to main is not allowed."
  done
}

check_clean() {
  local force=false arg
  for arg in "$@"; do
    case $arg in
      --force) force=true ;;
      -n | --dry-run) return 0 ;;
      --*) ;;
      -*)
        has_short_flag "$arg" n && return 0
        has_short_flag "$arg" f && force=true
        ;;
    esac
  done
  $force && block "git clean -f removes untracked files permanently. Ask the user for explicit confirmation first."
}

is_whole_tree() {
  [[ $1 == . || $1 == ./ || $1 == :/ ]]
}

check_checkout() {
  local arg
  for arg in "$@"; do
    is_whole_tree "$arg" && block "this command discards all uncommitted changes. Ask the user for explicit confirmation first."
  done
}

check_restore() {
  local staged=false worktree=false whole=false arg
  for arg in "$@"; do
    case $arg in
      --staged) staged=true ;;
      --worktree) worktree=true ;;
      --*) ;;
      -*)
        has_short_flag "$arg" S && staged=true
        has_short_flag "$arg" W && worktree=true
        ;;
      *) is_whole_tree "$arg" && whole=true ;;
    esac
  done
  # --staged alone only unstages, which loses nothing
  if $whole && { ! $staged || $worktree; }; then
    block "this command discards all uncommitted changes. Ask the user for explicit confirmation first."
  fi
}

check_git() {
  GIT_DIR_ARG=""

  # Skip git's global options to reach the subcommand
  while [ $# -gt 0 ]; do
    case $1 in
      -C)
        GIT_DIR_ARG=$2
        shift 2 || break
        ;;
      -c | --git-dir | --work-tree | --namespace) shift 2 || break ;;
      -*) shift ;;
      *) break ;;
    esac
  done

  local sub=$1
  shift

  case $sub in
    merge)
      [[ $1 == --abort ]] && return 0
      block "git merge is not allowed. Use 'git rebase <target-branch>' instead."
      ;;
    push) check_push "$@" ;;
    reset)
      local arg
      for arg in "$@"; do
        [[ $arg == --hard ]] && block "git reset --hard discards all local changes permanently. Ask the user for explicit confirmation first."
      done
      ;;
    clean) check_clean "$@" ;;
    checkout) check_checkout "$@" ;;
    restore) check_restore "$@" ;;
  esac
}

check_segment() {
  local words=() word
  read -ra words <<<"$1"

  # Skip env assignments and wrapper commands before git
  local i=0
  while [ $i -lt ${#words[@]} ]; do
    case ${words[$i]} in
      *=* | sudo | env | command | exec | time | nohup) i=$((i + 1)) ;;
      *) break ;;
    esac
  done

  [[ ${words[$i]} == git || ${words[$i]} == */git ]] || return 0

  # Strip simple surrounding quotes from each argument
  local args=()
  for word in "${words[@]:$((i + 1))}"; do
    word=${word#[\"\']}
    word=${word%[\"\']}
    args+=("$word")
  done

  check_git "${args[@]}"
}

# Split into simple commands on &&, ||, ;, |, newlines, subshells and backticks
SEGMENTS=$(sed -E 's/&&|\|\||[;|()`]/\n/g' <<<"$COMMAND")

while IFS= read -r segment; do
  check_segment "$segment"
done <<<"$SEGMENTS"

exit 0
