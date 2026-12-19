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

# Checks one simple command, given as its words
check_words() {
  local words=("$@") i j

  # Look for git or a shell anywhere, so wrappers (sudo -u x, nice -n 10, xargs) and shell keywords
  # don't hide it. This blocks e.g. "echo git reset --hard" too, which is fine
  for ((i = 0; i < ${#words[@]}; i++)); do
    case ${words[i]##*/} in
      git)
        check_git "${words[@]:i+1}"
        return
        ;;
      bash | sh | zsh | dash)
        for ((j = i + 1; j < ${#words[@]}; j++)); do
          if has_short_flag "${words[j]}" c; then
            check_command "${words[j + 1]}"
            return
          fi
        done
        ;;
      eval)
        check_command "${words[*]:i+1}"
        return
        ;;
    esac
  done
}

# The helpers below share check_command's locals (s, len, i, word, words, ...) through bash's
# dynamic scoping

flush_word() {
  if $has_word; then
    if $redirect; then
      redirect=false
    else
      words+=("$word")
    fi
  fi
  word=""
  has_word=false
}

flush_segment() {
  ((${#words[@]} > 0)) && check_words "${words[@]}"
  words=()
}

# At "$(" inside double quotes: checks the inner command and moves past the closing paren
read_subst() {
  local depth=0 start=$((i + 2)) j
  for ((j = i + 1; j < len; j++)); do
    case ${s:j:1} in
      '(') depth=$((depth + 1)) ;;
      ')')
        depth=$((depth - 1))
        ((depth == 0)) && break
        ;;
    esac
  done
  local inner=${s:start:j-start}
  i=$j
  check_command "$inner"
}

# At "((" of arithmetic: moves past the closing parens, so "<<" in there isn't read as a heredoc
skip_arith() {
  local depth=0
  for (( ; i < len; i++)); do
    case ${s:i:1} in
      '(') depth=$((depth + 1)) ;;
      ')')
        depth=$((depth - 1))
        ((depth == 0)) && return
        ;;
    esac
  done
}

# At a backtick inside double quotes: checks the inner command and moves past the closing one
read_backtick() {
  local rest=${s:i+1} inner
  inner=${rest%%\`*}
  i=$((i + 1 + ${#inner}))
  check_command "$inner"
}

# At "<<": records the heredoc delimiter, whose body is skipped at the end of the line
read_heredoc_delimiter() {
  flush_word
  local strip=0 delim=""
  i=$((i + 2))
  if [[ ${s:i:1} == - ]]; then
    strip=1
    i=$((i + 1))
  fi
  while [[ ${s:i:1} == [[:blank:]] ]]; do i=$((i + 1)); done
  while ((i < len)) && [[ ${s:i:1} != [[:space:]\;\&\|\(\)] ]]; do
    [[ ${s:i:1} == [\"\'] ]] || delim+=${s:i:1}
    i=$((i + 1))
  done
  i=$((i - 1))
  heredocs+=("$strip:$delim")
}

# At a newline: skips the bodies of heredocs started on the line just ended
skip_heredocs() {
  local entry strip delim rest line
  for entry in "${heredocs[@]}"; do
    strip=${entry%%:*}
    delim=${entry#*:}
    while ((i < len)); do
      rest=${s:i+1}
      line=${rest%%$'\n'*}
      i=$((i + 1 + ${#line}))
      [[ $strip == 1 ]] && line=${line#"${line%%[!$'\t']*}"}
      [[ $line == "$delim" ]] && break
    done
  done
  heredocs=()
}

# Splits a shell command into simple commands, respecting quotes, and checks each one
check_command() {
  local s=$1 len=${#1} i=0 c rest quote="" word="" has_word=false redirect=false
  local words=() heredocs=()

  while ((i < len)); do
    c=${s:i:1}
    if [[ $quote == "'" ]]; then
      if [[ $c == "'" ]]; then quote=""; else word+=$c; fi
    elif [[ $quote == '"' ]]; then
      case $c in
        '"') quote="" ;;
        \\)
          case ${s:i+1:1} in
            '$' | '`' | '"' | \\)
              i=$((i + 1))
              word+=${s:i:1}
              ;;
            *) word+=$c ;;
          esac
          ;;
        '`') read_backtick ;;
        '$') if [[ ${s:i+1:1} == '(' ]]; then read_subst; else word+=$c; fi ;;
        *) word+=$c ;;
      esac
    else
      case $c in
        "'" | '"')
          quote=$c
          has_word=true
          ;;
        \\)
          i=$((i + 1))
          [[ ${s:i:1} == $'\n' ]] || word+=${s:i:1}
          has_word=true
          ;;
        ' ' | $'\t') flush_word ;;
        '#')
          if $has_word; then
            word+=$c
          else
            rest=${s:i}
            rest=${rest%%$'\n'*}
            i=$((i + ${#rest} - 1))
          fi
          ;;
        '<' | '>' | '&')
          if [[ ${s:i:3} == '<<<' ]]; then
            flush_word
            i=$((i + 2))
            redirect=true
          elif [[ ${s:i:2} == '<<' ]]; then
            read_heredoc_delimiter
          elif [[ $c == '&' && ${s:i+1:1} != '>' ]]; then
            flush_word
            flush_segment
          else
            # Redirection: drop a leading fd number and the target
            [[ $word =~ ^[0-9]+$ ]] && has_word=false
            flush_word
            while [[ ${s:i+1:1} == [\<\>\&] ]]; do i=$((i + 1)); done
            redirect=true
          fi
          ;;
        $'\n')
          flush_word
          flush_segment
          skip_heredocs
          ;;
        '(')
          if [[ ${s:i+1:1} == '(' ]]; then
            skip_arith
          else
            flush_word
            flush_segment
          fi
          ;;
        ';' | '|' | ')' | '`')
          flush_word
          flush_segment
          ;;
        *)
          word+=$c
          has_word=true
          ;;
      esac
    fi
    i=$((i + 1))
  done

  flush_word
  flush_segment
}

check_command "$COMMAND"
exit 0
