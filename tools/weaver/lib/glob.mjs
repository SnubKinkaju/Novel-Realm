// The globs of `.weaver/project/`, read the way Weaver reads them. A glob matches a whole path:
//
// - `**/` crosses any number of folders, none included;
// - `**` is anything;
// - `*` stays within one path segment;
// - `?` is one character that is not `/`.
const TOKEN = /\*\*\/|\*\*|\*|\?|[.+^${}()|[\]\\]/g
const SOURCES = { '**/': '(?:.*/)?', '**': '.*', '*': '[^/]*', '?': '[^/]' }

export function globToRegExp(glob) {
  return new RegExp(`^${glob.replace(TOKEN, (token) => SOURCES[token] ?? `\\${token}`)}$`)
}
