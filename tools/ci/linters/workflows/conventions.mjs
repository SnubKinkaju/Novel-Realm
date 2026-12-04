/**
 * The conventions of the workflows and composite actions of `.github/` that neither jactionlint nor zizmor enforces as
 * this repository wants them, read from the file alone:
 *
 * - W1: a workflow sets `permissions: {}` at its top, and each job grants what it needs;
 * - W2: every `run:` step runs under bash, which adds `-eo pipefail`;
 * - W3: no workflow is triggered by `pull_request_target`;
 * - W4: every action and reusable workflow of another repository is pinned to a full commit SHA with its version in a
 *   comment, a Docker image to its digest;
 * - W5: a local action or reusable workflow is called through the self-repository syntax `$/...`;
 * - W6: a workflow triggered by `pull_request` declares a concurrency group, so the next push cancels the run;
 * - W7: a workflow triggered by `push` never sets `cancel-in-progress: true`, which would cancel the runs on main;
 * - W8: no `${{ }}` expression is written inside a script: its value reaches the script through `env:`.
 *
 * The messages carry no line number: check-workflows.mjs compares them between the base and the head of a change.
 */
import { entryAt, readYaml, textOf, valueAt } from './workflow-yaml.mjs'

const WORKFLOW = /^\.github\/workflows\/[^/]+\.ya?ml$/
const ACTION = /^\.github\/(?:.+\/)?action\.ya?ml$/
const FULL_SHA = /^[0-9a-f]{40}$/
const IMAGE_DIGEST = /@sha256:[0-9a-f]{64}$/
const VERSION_COMMENT = /^v?\d/
const EXPRESSION = /\$\{\{[\s\S]*?\}\}/g
const BASH = /^bash(?:\s|$)/
const DEFAULT_SHELL = 'the step runs under the default shell, without pipefail: set `defaults.run.shell: bash` at the top of the workflow'
// A composite action has no defaults: GitHub requires the shell of each `run:` step.
const NO_ACTION_SHELL = 'the step of a composite action names no shell: set `shell: bash`'

export const isWorkflow = (path) => WORKFLOW.test(path)

export const isAction = (path) => ACTION.test(path)

const mapEntries = (node) => (node?.kind === 'map' ? [...node.entries] : [])

const sequenceItems = (node) => (node?.kind === 'seq' ? node.items : [])

/** The events of a workflow, with the line that names each: `on` is a word, a list or a mapping. */
function triggersOf(root) {
  const on = entryAt(root, 'on')

  if (!on) return new Map()
  if (on.value.kind === 'scalar') return new Map([[on.value.value, on.line]])
  if (on.value.kind === 'seq') return new Map(on.value.items.map((item) => [textOf(item), item.line ?? on.line]))

  return new Map(mapEntries(on.value).map(([event, entry]) => [event, entry.line]))
}

function permissionFindings(root, report) {
  const permissions = entryAt(root, 'permissions')

  if (!permissions) {
    report('W1', 1, 'the workflow sets no top-level `permissions`: start it with `permissions: {}` and grant each job what it needs')
  } else if (permissions.value.kind !== 'map' || permissions.value.entries.size > 0) {
    report('W1', permissions.line, 'the top-level `permissions` grant every job of the workflow: set `permissions: {}` and grant each job what it needs')
  }
}

function triggerFindings(root, report) {
  const triggers = triggersOf(root)
  const onLine = entryAt(root, 'on')?.line ?? 1
  const concurrency = entryAt(root, 'concurrency')
  const group = concurrency?.value.kind === 'scalar' ? concurrency.value.value : textOf(valueAt(concurrency?.value, 'group'))

  if (triggers.has('pull_request_target')) {
    report('W3', triggers.get('pull_request_target'), '`pull_request_target` runs the code of a fork with the token and secrets of the repository: use `pull_request`')
  }

  if ((triggers.has('pull_request') || triggers.has('pull_request_target')) && !group) {
    report('W6', onLine, 'the workflow runs on pull requests without a `concurrency` group: the next push to a pull request does not cancel its run')
  }

  if (!triggers.has('push')) return

  const cancelled = [entryAt(root, 'concurrency', 'cancel-in-progress')]

  for (const [, job] of mapEntries(valueAt(root, 'jobs'))) cancelled.push(entryAt(job.value, 'concurrency', 'cancel-in-progress'))

  for (const entry of cancelled) {
    if (textOf(entry?.value) === 'true') {
      report('W7', entry.line, '`cancel-in-progress: true` on a workflow that runs on push cancels the runs on main: use `${{ github.event_name == \'pull_request\' }}`')
    }
  }
}

function usesFinding(entry, report) {
  const target = textOf(entry.value)

  if (!target || target.startsWith('$/')) return

  if (target.startsWith('./') || target.startsWith('../')) {
    report('W5', entry.line, `\`uses: ${target}\`: a local action or reusable workflow is called as \`$/${target.replace(/^\.\//, '')}\`, which runs it at the commit being run`)
    return
  }

  if (target.startsWith('docker://')) {
    if (!IMAGE_DIGEST.test(target)) report('W4', entry.line, `\`${target}\` is not pinned to its digest: pin the image to \`@sha256:<digest>\``)
    return
  }

  const at = target.lastIndexOf('@')
  const ref = at === -1 ? '' : target.slice(at + 1)
  const name = at === -1 ? target : target.slice(0, at)

  if (!FULL_SHA.test(ref)) {
    report('W4', entry.line, `\`${target}\` is not pinned to a full commit SHA: pin \`${name}\` to the 40-character SHA of a release, with its version in a comment`)
  } else if (!VERSION_COMMENT.test(entry.value.comment ?? '')) {
    report('W4', entry.line, `\`${name}\` is pinned to a SHA without its version: add the version after it as a comment, such as \`# v1.2.3\``)
  }
}

/** Every `${{ }}` of a script, at the line it is on. */
function expressionFindings(script, report) {
  const text = textOf(script)

  if (!text) return

  for (const match of text.matchAll(EXPRESSION)) {
    const line = script.block ? script.line + text.slice(0, match.index).split('\n').length - 1 : script.line

    report('W8', line, `\`${match[0]}\` is expanded into the script before it runs: pass it through \`env:\` and read the variable`)
  }
}

function stepFindings(step, inheritedShell, noShell, report) {
  const uses = entryAt(step, 'uses')
  const run = entryAt(step, 'run')

  if (uses) usesFinding(uses, report)
  if (uses && /^actions\/github-script@/.test(textOf(uses.value) ?? '')) expressionFindings(valueAt(step, 'with', 'script'), report)
  if (!run) return

  const shell = textOf(valueAt(step, 'shell')) ?? inheritedShell

  if (!shell) {
    report('W2', run.line, noShell)
  } else if (!BASH.test(shell)) {
    report('W2', run.line, `the step runs under \`${shell}\`: every \`run:\` step runs under bash`)
  }

  expressionFindings(run.value, report)
}

function workflowFindings(root, report) {
  const workflowShell = textOf(valueAt(root, 'defaults', 'run', 'shell'))

  permissionFindings(root, report)
  triggerFindings(root, report)

  for (const [, job] of mapEntries(valueAt(root, 'jobs'))) {
    const uses = entryAt(job.value, 'uses')
    const shell = textOf(valueAt(job.value, 'defaults', 'run', 'shell')) ?? workflowShell

    if (uses) usesFinding(uses, report)
    for (const step of sequenceItems(valueAt(job.value, 'steps'))) stepFindings(step, shell, DEFAULT_SHELL, report)
  }
}

function actionFindings(root, report) {
  for (const step of sequenceItems(valueAt(root, 'runs', 'steps'))) stepFindings(step, null, NO_ACTION_SHELL, report)
}

/** The findings `{ rule, file, line, message }` of the conventions in one file of `.github/`. */
export function conventionFindings(path, text) {
  const findings = []
  const report = (rule, line, message) => findings.push({ rule, file: path, line, message })
  const root = isWorkflow(path) || isAction(path) ? readYaml(text) : null

  if (root?.kind !== 'map') return findings
  if (isWorkflow(path)) workflowFindings(root, report)
  else actionFindings(root, report)

  return findings
}
