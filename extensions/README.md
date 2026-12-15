# Extensions

This folder holds the extensions of Novel Realm: the files that tell the engine of the Android app how to read each novel site. The app downloads them silently from the raw files of the `main` branch, starting with `index.json`, and keeps the copy bundled in its APK as the fallback. Nothing outside this folder depends on its paths, so it can move to a repository of its own: the app finds it through one build setting, `EXTENSIONS_INDEX_URL`.

## Layout

| Path | What it holds |
|---|---|
| `index.json` | Every theme and site file with its revision and the sha256 of its bytes, the logo of each site with the sha256 of its own, and `userAgentChromeFloor`, the lowest Chrome version the user agent of the app announces to the sites |
| `themes/<key>.json` | The defaults of a site template, such as Madara, shaped by `schema/theme.schema.json` |
| `sites/<language>/<key>.json` | One site: its name, language and address, then what it changes in its theme or the Kotlin class of the app that reads it, shaped by `schema/site.schema.json` |
| `icons/<brand>.png` | The logo of a site, a square PNG or WebP of 192 by 192 pixels that its site file names in `icon`; the languages of one site share one logo |
| `schema/` | The JSON Schemas of the index, of a theme file and of a site file |
| `build-index.mjs` | Checks each file against its schema, then rewrites `index.json` from the files, with Node and no dependency |
| `validate-schema.mjs` | The check of a file against its schema that `build-index.mjs` runs, with the zones of java.time |

Every file carries three integers. `schema` is the shape of the file, and an app refuses a shape newer than it knows. `revision` is the version of its content. `minAppEngine` is the oldest engine of the app that has the Kotlin the file needs: an older app shows the site as unavailable rather than broken.

## Change a file

1. Edit the theme or site file, and raise its `revision` by one.
2. Run `node build-index.mjs` in this folder, which refuses a file its schema refuses, such as an unknown key or a zone java.time does not know, and a file whose bytes changed while its revision did not.
3. Commit the file with `index.json`.

`node build-index.mjs --check` fails, writing nothing, when `index.json` is not what the script would write. The unit test `ExtensionsFolderGateTest` of the app decodes every file of this folder and checks the sha256 and the revisions of the index.

> [!NOTE]
> A site file holds only what differs from its theme. Its `overrides` merge onto the theme `defaults` key by key, and its `vocabulary` and `filters` onto those of the theme; a list is replaced, extended with `{"add": [...]}` or replaced with `{"set": [...]}`, and a key set to `null` takes the value back to the default of the engine.

## Logos

A site file names its logo in `icon`, such as `"icon": "icons/royalroad.png"`, and the index lists it with the sha256 of its bytes. The APK carries the logos with the site files, and a refresh of the index downloads a logo whose bytes the app lacks; a logo that fails to download keeps the copy at hand, and a site without one shows its letter. `build-index.mjs` refuses a logo that is not a square PNG or WebP of 192 pixels, and a file of `icons/` that no site names. A logo is taken once from the site itself, its touch icon or the large icon of its home page or web manifest, or, when the site offers nothing of 96 pixels or more, from the mark Wikimedia Commons hosts, the square symbol rather than the wordmark; it is brought to 192 pixels, centred on transparent padding when it is not square, and compressed without loss. To take a logo down, remove `icon` from the site files, raise their revision, delete the file of `icons/` and rebuild the index: a site the newest index lists without a logo shows its letter on every phone.

| Logo | Sites | Source | Licence |
|---|---|---|---|
| `icons/chikari.png` | `chikari` | https://chikari.moe/icon-192.png | Mark of Chikari |
| `icons/novelbin.png` | `novelbin` | https://novelbin.com/apple-touch-icon.png, 180 pixels brought to 192 | Mark of NovelBin |
| `icons/royalroad.png` | `royalroad` | https://www.royalroad.com/icons/android-chrome-192x192.png | Mark of Royal Road |
| `icons/archiveofourown.png` | `archiveofourown`, `archiveofourown-fr` | [File:Logo Archive of Our Own.svg](https://commons.wikimedia.org/wiki/File:Logo_Archive_of_Our_Own.svg), the red figure mark, centred on a square | GPL on Commons, by Archive of Our Own; a mark of the Organization for Transformative Works |
| `icons/wattpad.png` | `wattpad`, `wattpad-fr` | [File:Wattpad Logomark Orange (RGB HR).png](https://commons.wikimedia.org/wiki/File:Wattpad_Logomark_Orange_%28RGB_HR%29.png), the "W" mark, centred on a square | Public domain on Commons, as a simple mark; a trademark of Wattpad |

> [!NOTE]
> Each logo is the mark of its site and belongs to its owner. Novel Realm uses it only to name the source it reads, as Mihon's extensions and LNReader's plugins show theirs, and removes it at the request of the site.

## Themes

| Theme | Engine | Sites |
|---|---|---|
| `themes/madara.json` | `madara`, ported from keiyoushi's Madara | The WordPress sites of the Madara theme and its WP Manga plugin, their works of text |
| `themes/lightnovelwp.json` | `lightnovelwp`, from the facts of LNReader's lightnovelwp template | The WordPress sites of the lightnovelwp theme, with their `/series/` page |

A theme file gives its engine in `engine.kind`, one of the closed list of the app, and the defaults, vocabulary and filters of its sites. A site that needs code beside its theme names a class of the app in `kotlin`, a subclass of the engine of its theme. [Extensions](../docs/features/extensions.md#themes-and-site-files) explains each setting, the named behaviours a file chooses from, and how to add a site.
