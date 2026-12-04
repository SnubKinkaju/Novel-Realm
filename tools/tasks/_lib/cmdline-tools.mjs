/**
 * Reads Google's repository listing of the Android SDK on stdin and prints the SHA-1 and the file name of the
 * cmdline-tools archive listed as latest for a system, separated by a space. Exits 1 when the listing has none.
 *
 *   node cmdline-tools.mjs <linux|mac> < repository2-3.xml
 *
 * Used by install_cmdline_tools in android.sh.
 */
import { readFileSync } from 'node:fs'

const system = process.argv[2]
const xml = readFileSync(0, 'utf8')
const block = /<remotePackage path="cmdline-tools;latest">([\s\S]*?)<\/remotePackage>/.exec(xml)?.[1] ?? ''
const archive = [...block.matchAll(/<archive>([\s\S]*?)<\/archive>/g)]
  .map((match) => match[1])
  .find((candidate) => candidate.includes(`commandlinetools-${system}-`))

if (!archive) process.exit(1)

console.log(/<checksum[^>]*>([0-9a-f]+)</.exec(archive)[1], /<url>([^<]+)</.exec(archive)[1])
