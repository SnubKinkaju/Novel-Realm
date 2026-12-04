# What counts as a mention of the agent that wrote a change, shared by P3 for commit messages and by
# pr-description.sh for the description of a pull request: nothing published names the tool that wrote it, the owner
# signs the work. Sourced, never run: `agent_mention <text>` prints the first line of the text that mentions an agent.
# shellcheck shell=bash

# A co-signature or a session trailer, a "Generated with" line naming an agent, or a link to an agent's session.
readonly AGENT_TRAILER_RE='^[[:space:]]*(co-authored-by|claude-session|codex-session):'
readonly AGENT_GENERATED_RE='generated (with|by) .*(claude|codex|chatgpt|copilot|cursor|gemini)'
readonly AGENT_SESSION_RE='claude\.ai/code|chatgpt\.com/codex'

agent_mention() {
  local text=$1

  printf '%s\n' "$text" \
    | grep -Ei -m 1 -e "$AGENT_TRAILER_RE" -e "$AGENT_GENERATED_RE" -e "$AGENT_SESSION_RE" \
    || true
}
