#!/usr/bin/env node
// Checks that R8 kept, under their own names, the members through which kotlinx.serialization finds the serializer of
// every @Serializable class of the app at runtime (serializer<T>(), KClass.serializer(), Navigation's typed routes):
//   object            INSTANCE and serializer() on the object
//   class             Companion on the class, serializer(...) on its Companion
//   enum, sealed      Companion on the class, serializer(...) on its Companion
//   enum property     its own class name: Navigation finds the class of an enum route argument with Class.forName
// mise app:release runs it on every release build, the Release workflow's included.
// Usage: DEXDUMP=<build-tools>/dexdump check-serializers.mjs <compiled classes dir> <mapping.txt> <apk>
// The classes are the input of R8 (build/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes); the
// mapping (build/outputs/mapping/release/mapping.txt) and the APK are its output.
import { execFileSync } from 'node:child_process';
import { mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, relative } from 'node:path';

const [classesDir, mappingFile, apkFile] = process.argv.slice(2);
const dexdump = process.env.DEXDUMP ?? 'dexdump';

if (!classesDir || !mappingFile || !apkFile) {
  console.error('usage: DEXDUMP=<build-tools>/dexdump check-serializers.mjs <classes dir> <mapping.txt> <apk>');
  process.exit(2);
}

const walk = (dir) => readdirSync(dir, { withFileTypes: true }).flatMap((entry) =>
  entry.isDirectory() ? walk(join(dir, entry.name)) : entry.name.endsWith('.class') ? [join(dir, entry.name)] : []);

const classFiles = walk(join(classesDir, 'com/novelrealm'));
const classNames = new Set(classFiles.map((file) => relative(classesDir, file).replace(/\.class$/, '').replaceAll('/', '.')));

// The fields and methods of every class, read with javap in batches.
const members = new Map();

for (let start = 0; start < classFiles.length; start += 400) {
  const output = execFileSync('javap', ['-p', ...classFiles.slice(start, start + 400)], { maxBuffer: 1 << 28 }).toString();
  let current = null;

  for (const line of output.split('\n')) {
    const header = line.match(/^\S.*?(?:class|interface|enum) ([\w.$]+)/);
    if (header && !line.startsWith('Compiled from')) {
      current = { fields: new Set(), methods: new Set(), fieldTypes: new Set(), isEnum: / extends java\.lang\.Enum</.test(line) };
      members.set(header[1], current);
      continue;
    }
    if (!current || !line.startsWith('  ')) continue;
    const method = line.match(/\s([\w$<>]+)\(/);
    const field = line.match(/\s([\w.$\[\]<>]+) ([\w$]+);$/);
    if (method) current.methods.add(method[1]);
    else if (field) {
      current.fields.add(field[2]);
      current.fieldTypes.add(field[1]);
    }
  }
}

// What each serializable class needs to keep, under its own name.
const requirements = [];

for (const [name, info] of members) {
  const companion = members.get(`${name}$Companion`);
  const isObject = info.fields.has('INSTANCE') && info.fields.has('$cachedSerializer$delegate');
  const hasGeneratedSerializer = classNames.has(`${name}$$serializer`);
  const hasCachedCompanion = companion?.fields.has('$cachedSerializer$delegate');

  if (hasGeneratedSerializer) {
    for (const type of info.fieldTypes) {
      if (members.get(type)?.isEnum) requirements.push([name, type, type, 'name']);
    }
  }

  if (isObject) {
    requirements.push([name, name, 'INSTANCE', 'field'], [name, name, 'serializer', 'method']);
  } else if ((hasGeneratedSerializer || hasCachedCompanion) && companion?.methods.has('serializer')) {
    requirements.push([name, name, 'Companion', 'field'], [name, `${name}$Companion`, 'serializer', 'method']);
  }
}

// The classes of the APK, read with dexdump: what R8 left, under the names it left. The mapping gives the residual name
// of each original class; it lists every class R8 kept, but not the members it kept under their own names.
const residual = new Map();

for (const line of readFileSync(mappingFile, 'utf8').split('\n')) {
  const header = line.match(/^(\S+) -> (\S+):$/);
  if (header) residual.set(header[1], header[2]);
}

const dexDir = mkdtempSync(join(tmpdir(), 'dex-'));
execFileSync('unzip', ['-q', '-o', apkFile, 'classes*.dex', '-d', dexDir]);
const dexFiles = readdirSync(dexDir).map((name) => join(dexDir, name));
const dump = execFileSync(dexdump, dexFiles, { maxBuffer: 1 << 30 }).toString();
rmSync(dexDir, { recursive: true });

const dex = new Map();
let current = null;
let section = null;

for (const line of dump.split('\n')) {
  const header = line.match(/^  Class descriptor  : 'L(.+);'$/);
  if (header) {
    current = { fields: new Set(), methods: new Set() };
    dex.set(header[1].replaceAll('/', '.'), current);
    continue;
  }
  if (/^  (Static|Instance) fields/.test(line)) section = 'fields';
  else if (/^  (Direct|Virtual) methods/.test(line)) section = 'methods';
  const name = line.match(/^ {6}name {10}: '(.+)'$/);
  if (current && section && name) current[section].add(name[1]);
}

const serializable = new Set(requirements.map(([owner]) => owner));
const failures = new Map();

for (const [owner, holder, member, kind] of requirements) {
  // A class R8 removed whole is never reached at runtime, so its serializer is never looked up.
  if (!residual.has(owner)) continue;
  const kept = dex.get(residual.get(holder));
  const renamed = kind === 'name' && residual.get(holder) !== holder;
  const problem = kind === 'name' ? (!kept || renamed ? `enum ${holder} removed or renamed` : null)
    : !kept ? `${holder} removed` : !kept[`${kind}s`].has(member) ? `${member} removed or renamed` : null;
  if (problem) failures.set(owner, [...(failures.get(owner) ?? []), problem]);
}

const objects = requirements.filter(([, , member]) => member === 'INSTANCE').length;
const enums = new Set(requirements.filter(([, , , kind]) => kind === 'name').map(([, holder]) => holder)).size;
const app = [...serializable].filter((name) => name.startsWith('com.novelrealm.mobile.')).length;
console.log(`${serializable.size} @Serializable classes checked (${objects} objects; ${app} of the app, ${serializable.size - app} of the generated client; ${enums} enum properties), ${failures.size} whose serializer R8 made unreachable.`);

for (const [owner, problems] of [...failures].sort()) console.log(`  ${owner}: ${problems.join(', ')}`);
process.exit(failures.size === 0 ? 0 : 1);
