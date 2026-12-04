# Finds the shell scripts of the repository, for lint:shell and format:shell. Sourced, never run; its functions read
# git from the root of the repository, where the tasks cd first.
# shellcheck shell=bash

# Prints the shell scripts among the given paths, one per line. shfmt recognises them by extension and by shebang,
# and leaves out what .editorconfig ignores (the Gradle wrappers); a path deleted from the working tree is skipped.
shell_scripts_among() {
  local path
  local files=()

  for path in "$@"; do
    if [[ -f $path ]]; then
      files+=("$path")
    fi
  done

  if ((${#files[@]} > 0)); then
    shfmt --find --apply-ignore -- "${files[@]}"
  fi
}

# Prints every shell script git knows of, the new files not yet added included.
every_shell_script() {
  local listing
  local paths=()

  listing=$(git ls-files --cached --others --exclude-standard)
  mapfile -t paths <<< "$listing"
  shell_scripts_among "${paths[@]}"
}

# Prints the shell scripts a change touches: base..head, or base..working tree with the new files when head is empty.
changed_shell_scripts() {
  local base=$1
  local head=$2
  local listing
  local paths=()

  if [[ -n $head ]]; then
    listing=$(git diff --name-only --no-renames "$base" "$head")
  else
    listing=$(git diff --name-only --no-renames "$base")
    listing+=$'\n'$(git ls-files --others --exclude-standard)
  fi

  mapfile -t paths <<< "$listing"
  shell_scripts_among "${paths[@]}"
}

require_shell_tools() {
  local tool

  for tool in shellcheck shfmt; do
    command -v "$tool" > /dev/null || fail "$tool is missing: mise install installs it (mise.toml pins it)."
  done
}
