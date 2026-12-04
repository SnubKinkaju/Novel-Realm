/**
 * Which tests of the web client a unit of work calls for, and which of their failures are the machine's and not the
 * unit's.
 */
const isCode = (path) => /\.(ts|tsx)$/.test(path) && !path.endsWith('.d.ts')

/**
 * The code of the web client in a unit: `files` are the unit's, `folder` is the web client from the repository root,
 * and the paths given back are from the web client, as its tools take them.
 */
export function webScope(files, folder) {
  const code = files.filter((file) => file.path.startsWith(`${folder}/`) && isCode(file.path))
  const codeFiles = code.filter((file) => file.status !== 'D').map((file) => file.path.slice(folder.length + 1))

  return {
    codeFiles,
    sourceFiles: codeFiles.filter((path) => path.startsWith('src/')),
    deletesCode: code.some((file) => file.status === 'D'),
  }
}

/** The arguments of the vitest run of a unit, whose coverage report goes to `coverageDir` for the changed lines only. */
export function vitestArgs({ codeFiles, sourceFiles, deletesCode }, coverageDir) {
  return [
    // No test is related to a file that is gone, though one may still expect it: every test runs.
    ...(deletesCode ? ['run'] : ['related', ...codeFiles, '--run']),
    '--passWithNoTests',
    '--maxWorkers=50%',
    '--coverage',
    '--coverage.reportOnFailure',
    `--coverage.reportsDirectory=${coverageDir}`,
    '--coverage.reporter=json',
    ...['lines', 'functions', 'branches', 'statements'].map((metric) => `--coverage.thresholds.${metric}=0`),
    ...(sourceFiles.length > 0 ? sourceFiles.map((path) => `--coverage.include=${path}`) : ['--coverage.include=__none__']),
  ]
}

/**
 * The test files that failed in a run where tests only timed out, as they do while every check competes for the CPU:
 * they are worth running again alone. None when the run shows a failure of another kind.
 */
export function flakyFiles(output) {
  const onlyTimeouts = output.includes('Test timed out') && !/AssertionError|expected .* to|TypeError|ReferenceError/.test(output)

  return onlyTimeouts ? [...new Set([...output.matchAll(/FAIL\s+\|\w+\|\s+(\S+\.(?:test|spec)\.tsx?)/g)].map((match) => match[1]))] : []
}
