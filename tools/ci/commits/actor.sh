# Sourced by the reference-transaction hook. actor_of prints "owner", "agent claude" or "agent codex" for the process
# that called the script, from its /proc ancestry.

# actor_test_overlay <git-common-dir> prints GATES_PROC_ROOT, the fake /proc of the tests, when the repository lies
# under /tmp as theirs do. Anywhere else the variable is ignored: it cannot make an agent pass for the owner.
actor_test_overlay() {
  local dir tmp
  [[ -n ${GATES_PROC_ROOT:-} ]] || return 0
  dir=$(realpath -- "$1" 2>/dev/null) || return 0
  tmp=$(realpath -- /tmp) || return 0
  [[ $dir == "$tmp"/* ]] && printf '%s' "$GATES_PROC_ROOT"
  return 0
}

actor_proc_dir() { # actor_proc_dir <overlay> <pid>
  if [[ -n $1 && -r $1/$2/stat ]]; then
    printf '%s/%s' "$1" "$2"
  else
    printf '/proc/%s' "$2"
  fi
}

actor_agent_of() { # actor_agent_of <comm> <exe>
  case $1 in
    claude) printf 'claude'; return ;;
    codex) printf 'codex'; return ;;
  esac
  if [[ $2 == */claude/versions/* && ${2##*/claude/versions/} != */* ]]; then
    printf 'claude'
  elif [[ $2 == */codex ]]; then
    printf 'codex'
  fi
}

# CODEX_CI=1 tells the shell of the Codex agent from the `!` command the owner types in Codex, which stays the owner's.
actor_of() { # actor_of [overlay]
  local overlay=${1:-} pid=$PPID depth=0 dir comm exe stat agent=""
  while [[ $pid -gt 1 && $depth -lt 64 ]]; do
    dir=$(actor_proc_dir "$overlay" "$pid")
    [[ -r $dir/stat ]] || break
    read -r comm < "$dir/comm" || comm=""
    exe=$(readlink -- "$dir/exe" 2>/dev/null) || exe=""
    agent=$(actor_agent_of "$comm" "$exe")
    [[ -n $agent ]] && break
    read -r stat < "$dir/stat" || break
    read -r _ pid _ <<< "${stat##*) }"
    depth=$((depth + 1))
  done
  if [[ -z $agent || ( $agent == codex && ${CODEX_CI:-} != 1 ) ]]; then
    printf 'owner\n'
  else
    printf 'agent %s\n' "$agent"
  fi
}
