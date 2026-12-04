/**
 * Reads a Kotlin or Java source the way the compiler tells its comments from its code: string literals (`"..."`, raw
 * and text blocks `"""..."""`, Kotlin templates `${...}` included) and character literals hide what looks like a
 * comment, and Kotlin block comments nest where a Java one ends at its first closing mark.
 *
 * `scan(source, path)` gives `{ comments, code }`: each comment with its text and its first and last lines (1-based),
 * and the source with every comment and every literal blanked to spaces, line breaks kept, so that a pattern searched in `code`
 * matches code only and keeps its line.
 */
const blank = (text) => text.replace(/[^\n]/g, ' ')

function lineAt(source, offset) {
  let line = 1

  for (let index = 0; index < offset; index += 1) if (source[index] === '\n') line += 1

  return line
}

// The end of a block comment opened at `start`, nested ones included in Kotlin; the end of the source when it never closes.
function blockCommentEnd(source, start, nested) {
  if (!nested) {
    const close = source.indexOf('*/', start + 2)

    return close === -1 ? source.length : close + 2
  }

  let depth = 0
  let index = start

  while (index < source.length) {
    if (source.startsWith('/*', index)) {
      depth += 1
      index += 2
    } else if (source.startsWith('*/', index)) {
      depth -= 1
      index += 2
      if (depth === 0) return index
    } else {
      index += 1
    }
  }

  return source.length
}

// The end of a Kotlin template `${...}` opened at `start`, which may hold braces and strings of its own.
function templateEnd(source, start) {
  let depth = 0
  let index = start + 1

  while (index < source.length) {
    const char = source[index]

    if (char === '"') index = stringEnd(source, index, true)
    else {
      if (char === '{') depth += 1
      if (char === '}') depth -= 1
      index += 1
      if (depth === 0) return index
    }
  }

  return source.length
}

// The end of the string literal that opens at `start`, raw or not; Kotlin's hold templates.
function stringEnd(source, start, kotlin) {
  const raw = source.startsWith('"""', start)
  let index = start + (raw ? 3 : 1)

  while (index < source.length) {
    if (raw && source.startsWith('"""', index)) {
      index += 3
      while (source[index] === '"') index += 1
      return index
    }

    const char = source[index]

    if (!raw && char === '\\') index += 2
    else if (!raw && (char === '"' || char === '\n')) return index + 1
    else if (kotlin && source.startsWith('${', index)) index = templateEnd(source, index)
    else index += 1
  }

  return source.length
}

function charEnd(source, start) {
  const close = source.indexOf("'", start + (source[start + 1] === '\\' ? 3 : 2))

  return close === -1 || close - start > 12 ? start + 1 : close + 1
}

/** `path` tells the language: a `.java` file has no nested comment and no template. */
export function scan(source, path = '') {
  // Kotlin, unless the path names a Java file.
  const nested = !path.endsWith('.java')
  const comments = []
  let code = ''
  let index = 0

  while (index < source.length) {
    let end = index
    let comment = false

    if (source.startsWith('//', index)) {
      end = source.indexOf('\n', index)
      end = end === -1 ? source.length : end
      comment = true
    } else if (source.startsWith('/*', index)) {
      end = blockCommentEnd(source, index, nested)
      comment = true
    } else if (source[index] === '"') {
      end = stringEnd(source, index, nested)
    } else if (source[index] === "'") {
      end = charEnd(source, index)
    } else {
      code += source[index]
      index += 1
      continue
    }

    const text = source.slice(index, end)

    if (comment) comments.push({ text, start: lineAt(source, index), end: lineAt(source, end - 1) })

    code += blank(text)
    index = end
  }

  return { comments, code }
}
