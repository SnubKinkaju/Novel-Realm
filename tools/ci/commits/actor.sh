# Who runs git: actor_of prints "owner", "agent claude" or "agent codex" for the process that called the script, from
# its /proc ancestry. Sourced by the reference-transaction hook, which runs under `bash --posix`; never run.
# shellcheck shell=bash

# actor_test_overlay <git-common-dir> prints GATES_PROC_ROOT, the fake /proc of the tests, when the repository lies
# under /tmp as theirs do. Anywhere else the variable is ignored: it cannot make an agent pass for the owner.
actor_test_overlay() {
  local dir tmp

  [[ -n ${GATES_PROC_ROOT:-} ]] || return 0
  dir=$(realpath -- "$1" 2> /dev/null) || return 0
  tmp=$(realpath -- /tmp) || return 0

  [[ $dir == "$tmp"/* ]] && printf '%s' "$GATES_PROC_ROOT"

  return 0
}

# actor_proc_dir <overlay> <pid> prints the /proc folder of the process, from the overlay of the tests when it has one.
actor_proc_dir() {
  local overlay=$1
  local pid=$2

  if [[ -n $overlay && -r $overlay/$pid/stat ]]; then
    printf '%s/%s' "$overlay" "$pid"
  else
    printf '/proc/%s' "$pid"
  fi
}

# actor_agent_of <comm> <exe> prints the agent a process is, by its name or its executable, or nothing.
actor_agent_of() {
  local comm=$1
  local exe=$2

  case $comm in
    claude)
      printf 'claude'
      return
      ;;
    codex)
      printf 'codex'
      return
      ;;
    *) ;; # Any other name: the executable decides, below.
  esac

  if [[ $exe == */claude/versions/* && ${exe##*/claude/versions/} != */* ]]; then
    printf 'claude'
  elif [[ $exe == */codex ]]; then
    printf 'codex'
  fi
}

# actor_of [overlay] walks up from the parent process until it meets an agent, at most 64 levels.
# CODEX_CI=1 tells the shell of the Codex agent from the `!` command the owner types in Codex, which stays the owner's.
actor_of() {
  local overlay=${1:-}
  local pid=$PPID
  local depth=0
  local agent=''
  local dir comm exe stat

  while ((pid > 1 && depth < 64)); do
    dir=$(actor_proc_dir "$overlay" "$pid")
    [[ -r $dir/stat ]] || break

    read -r comm < "$dir/comm" || comm=''
    exe=$(readlink -- "$dir/exe" 2> /dev/null) || exe=''
    agent=$(actor_agent_of "$comm" "$exe")
    [[ -n $agent ]] && break

    read -r stat < "$dir/stat" || break
    read -r _ pid _ <<< "${stat##*) }"
    depth=$((depth + 1))
  done

  if [[ -z $agent || ($agent == codex && ${CODEX_CI:-} != 1) ]]; then
    printf 'owner\n'
  else
    printf 'agent %s\n' "$agent"
  fi
}
