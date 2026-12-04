#!/usr/bin/env bash
# Writes one comment on the pull request, found again by its marker and rewritten on every run rather than piling up.
#
#   sticky-comment.sh <marker> <body-file>
#
# Environment: GH_TOKEN, REPOSITORY (owner/name) and PR (the pull request number).
set -euo pipefail

# GitHub refuses a comment over 65,536 characters; the job summary keeps the whole report.
readonly COMMENT_LIMIT=60000

fail() {
  echo "$*" >&2
  exit 1
}

# Prints the body, cut to the size GitHub accepts, with a line saying where the rest is.
bounded_body() {
  local body_file=$1
  local size

  size=$(wc -c < "$body_file")

  if ((size <= COMMENT_LIMIT)); then
    cat -- "$body_file"
    return
  fi

  head -c "$COMMENT_LIMIT" -- "$body_file"
  printf '\n\n_Truncated: the full report is in the job summary._\n'
}

# Prints the id of the comment that starts with the marker, or nothing.
existing_comment() {
  local marker=$1

  gh api --paginate "repos/$REPOSITORY/issues/$PR/comments" \
    --jq ".[] | select(.body | startswith(\"$marker\")) | .id" \
    | head -n 1
}

main() {
  local marker=${1:-}
  local body_file=${2:-}
  local comment_id

  [[ -n $marker && -f $body_file ]] || fail "usage: sticky-comment.sh <marker> <body-file>"
  [[ -n ${GH_TOKEN:-} && -n ${REPOSITORY:-} && -n ${PR:-} ]] || fail "GH_TOKEN, REPOSITORY and PR must be set."

  bounded_body "$body_file" > "$body_file.bounded"
  comment_id=$(existing_comment "$marker")

  if [[ -n $comment_id ]]; then
    gh api --method PATCH "repos/$REPOSITORY/issues/comments/$comment_id" -F "body=@$body_file.bounded" > /dev/null
  else
    gh api "repos/$REPOSITORY/issues/$PR/comments" -F "body=@$body_file.bounded" > /dev/null
  fi
}

main "$@"
