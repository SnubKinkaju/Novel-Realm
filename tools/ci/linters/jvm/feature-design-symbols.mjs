import { scan } from './lexer.mjs'

const material = {
  NrButton: 'Button TextButton FilledTonalButton OutlinedButton ElevatedButton ExtendedFloatingActionButton FloatingActionButton',
  NrIconButton: 'IconButton FilledIconButton IconToggleButton OutlinedIconButton',
  NrTextField: 'TextField OutlinedTextField BasicTextField',
  NrSearchField: 'SearchBar DockedSearchBar',
  NrText: 'Text',
  NrIcon: 'Icon',
  NrSurface: 'Surface Card ElevatedCard OutlinedCard',
  NrDivider: 'Divider HorizontalDivider VerticalDivider',
  NrTopBarSpec: 'TopAppBar MediumTopAppBar LargeTopAppBar CenterAlignedTopAppBar',
  NrScreen: 'Scaffold PullToRefreshBox PullToRefreshContainer',
  NrChip: 'FilterChip InputChip SuggestionChip AssistChip',
  NrSwitch: 'Switch Checkbox TriStateCheckbox RadioButton',
  NrSlider: 'Slider RangeSlider',
  NrTabs: 'Tab TabRow PrimaryTabRow SecondaryTabRow ScrollableTabRow',
  NrMenu: 'DropdownMenu DropdownMenuItem',
  NrConfirmDialog: 'AlertDialog BasicAlertDialog',
  NrBottomSheet: 'ModalBottomSheet BottomSheetScaffold',
  NrProgress: 'LinearProgressIndicator CircularProgressIndicator',
  NrSnackbarHost: 'Snackbar SnackbarHost',
  NrBadge: 'Badge BadgedBox',
  NrSegments: 'SegmentedButton SingleChoiceSegmentedButtonRow MultiChoiceSegmentedButtonRow',
}

const replacements = new Map(Object.entries(material).flatMap(([kit, symbols]) => symbols.split(' ').map((name) => [name, kit])))
const packages = ['androidx.compose.material', 'androidx.compose.material3', 'androidx.compose.material3.pulltorefresh']
const natives = new Map([
  ['androidx.compose.ui.unit.dp', 'NrSpace, NrSize or a typed geometry'],
  ['androidx.compose.ui.unit.Dp', 'NrSpace, NrSize or a typed geometry'],
  ['androidx.compose.ui.graphics.Color', 'LocalNrAppearance.current.colors'],
  ['android.graphics.Color', 'LocalNrAppearance.current.colors'],
  ['androidx.compose.ui.res.colorResource', 'LocalNrAppearance.current.colors'],
  ['androidx.compose.foundation.shape.RoundedCornerShape', 'NrShape'],
  ['androidx.compose.foundation.text.BasicTextField', 'NrTextField'],
])

// The repository lexer masks entire string literals. Restore executable template bodies, including nested strings.
function templateCode(source) {
  const result = scan(source, 'source.kt').code.split('')
  let at = 0

  function blockComment() {
    at += 2
    let level = 1
    while (at < source.length && level) {
      if (source.startsWith('/*', at)) { level++; at += 2 }
      else if (source.startsWith('*/', at)) { level--; at += 2 }
      else at++
    }
  }

  function quoted(delimiter) {
    at += delimiter.length
    while (at < source.length) {
      if (source.startsWith(delimiter, at)) { at += delimiter.length; return }
      if (delimiter !== '"""' && source[at] === '\\') { at += 2; continue }
      if (delimiter !== "'" && source[at] === '$' && source[at + 1] === '{') {
        at += 2
        code(true)
      } else at++
    }
  }

  function code(template) {
    let level = 0
    while (at < source.length) {
      if (source.startsWith('//', at)) {
        const end = source.indexOf('\n', at)
        at = end < 0 ? source.length : end
      } else if (source.startsWith('/*', at)) blockComment()
      else if (source.startsWith('"""', at)) quoted('"""')
      else if (source[at] === '"' || source[at] === "'") quoted(source[at])
      else {
        const char = source[at]
        if (template && char === '}' && level === 0) { at++; return }
        if (char === '{') level++
        if (char === '}') level--
        if (template) result[at] = char
        at++
      }
    }
  }

  code(false)
  return result.join('')
}

function importsOf(code) {
  const explicit = new Map()
  const stars = new Set()
  const body = code.replace(/^[ \t]*(?:package|import)\s+([\w.*]+)(?:[ \t]+as[ \t]+(\w+))?[^\n]*/gm, (line, name, alias) => {
    if (line.trimStart().startsWith('import')) {
      if (name.endsWith('.*')) stars.add(name.slice(0, -2))
      else explicit.set(alias ?? name.split('.').at(-1), name)
    }
    return line.replace(/[^\n]/g, ' ')
  })
  return { explicit, stars, body }
}

function tokenize(body) {
  let line = 1
  const tokens = []
  for (const match of body.matchAll(/\n|[A-Za-z_]\w*|0[xX][\dA-Fa-f_]+|(?:\d[\d_]*\.\d+|\d[\d_]*)(?:[fFL])?|[^\s]/g)) {
    if (match[0] === '\n') line++
    else tokens.push({ value: match[0], line })
  }
  return tokens
}

function replacement(name) {
  if (natives.has(name)) return natives.get(name)
  const dot = name.lastIndexOf('.')
  return packages.includes(name.slice(0, dot)) ? replacements.get(name.slice(dot + 1)) : undefined
}

function resolve(name, imports, locals) {
  if (name.startsWith('android.')) return name
  if (name.startsWith('androidx.')) return name
  if (locals.has(name)) return
  if (imports.explicit.has(name)) return imports.explicit.get(name)
  const candidates = [...imports.stars].map((prefix) => prefix + '.' + name).filter(replacement)
  return candidates[0]
}

function chainBefore(tokens, i) {
  let start = i
  while (tokens[start - 1]?.value === '.' && /^[A-Za-z_]\w*$/.test(tokens[start - 2]?.value ?? '')) start -= 2
  return tokens.slice(start, i + 1).map((token) => token.value).join('')
}

function expression(tokens, index, dimension) {
  if (dimension) {
    let start = index - 2
    if (tokens[start]?.value === ')') {
      let depth = 1
      while (start > 0 && depth > 0) {
        const value = tokens[--start].value
        if (value === ')') depth++
        if (value === '(') depth--
      }
    }
    if (tokens[start - 1]?.value === '-') start--
    return tokens.slice(Math.max(start, 0), index - 1).map((token) => token.value).join(' ')
  }
  if (tokens[index + 1]?.value !== '(') return tokens[index + 2]?.value ?? '{}'
  let end = index + 1
  let depth = 0
  do {
    const value = tokens[end++].value
    if (value === '(') depth++
    if (value === ')') depth--
  } while (end < tokens.length && depth > 0)
  return tokens.slice(index + 1, end).map((token) => token.value).join(' ')
}

export function inventory(source, file) {
  const imports = importsOf(templateCode(source))
  const tokens = tokenize(imports.body)
  const locals = new Set([...imports.body.matchAll(/\b(?:fun|class|typealias|object)\s+(\w+)/g)].map((match) => match[1]))
  const declarations = []
  let depth = 0
  const found = []

  for (const [i, token] of tokens.entries()) {
    const name = token.value
    if (name === '{') depth++
    if (name === '}') {
      depth--
      while (declarations.at(-1)?.depth > depth) declarations.pop()
    }
    if (['fun', 'val', 'var', 'class', 'object'].includes(name)) {
      while (declarations.at(-1)?.depth >= depth) declarations.pop()
      declarations.push({ depth, name: tokens[i + 1]?.value })
      continue
    }
    if (i > 0 && ['fun', 'class', 'object', 'val', 'var', 'typealias'].includes(tokens[i - 1].value)) continue

    const qualified = chainBefore(tokens, i)
    const full = qualified.startsWith('android.') || qualified.startsWith('androidx.')
    const symbol = resolve(full ? qualified : name, imports, locals)
    const kit = symbol && replacement(symbol)
    if (!kit) continue
    const next = tokens[i + 1]?.value
    const isDp = symbol === 'androidx.compose.ui.unit.dp' && tokens[i - 1]?.value === '.'
    const isColor = symbol.endsWith('.Color') && next === '.' && /^(White|Black|Transparent|Red|Blue|Green|Gray|LightGray|DarkGray|Yellow|Cyan|Magenta|parseColor)$/.test(tokens[i + 2]?.value)
    const isCall = next === '(' || next === '{'
    if (!isDp && !isColor && !isCall) continue
    if (!isDp && !full && tokens[i - 1]?.value === '.') continue

    const ambiguous = !full && !imports.explicit.has(name) && imports.stars.size > 1
    const hint = ambiguous ? ' (star imports require Kotlin type resolution)' : ''
    const owner = declarations.map((declaration) => declaration.name).join('/')
    const shape = expression(tokens, i, isDp)
    found.push({ file, line: token.line, symbol, ambiguous, key: JSON.stringify([owner, symbol, shape]), message: symbol + ' → ' + kit + hint })
  }
  return found
}

// Counts belong to one file and declaration. Identical uses each consume one occurrence of the old expression.
export function additions(before, after) {
  const counts = new Map()
  for (const item of before) counts.set(item.key, (counts.get(item.key) ?? 0) + 1)
  return after.filter((item) => {
    const left = counts.get(item.key) ?? 0
    if (left === 0) return true
    counts.set(item.key, left - 1)
    return false
  })
}
