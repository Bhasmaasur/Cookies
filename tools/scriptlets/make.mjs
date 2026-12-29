// Packs uBlock Origin's own scriptlets (GPL-3.0, https://github.com/gorhill/uBlock) into the file Cookies reads them from,
// app/src/main/assets/scriptlets/ubo.json. Nothing in them is changed; only comments and spare blanks go.
//
//   git clone --depth 1 https://github.com/gorhill/uBlock
//   npm i terser   (in a folder of its own, given as the second argument)
//   node make.mjs /path/to/uBlock /path/to/folder-with-terser
//
// They're part of the app, never fetched by it: a list can only ask for one by name.
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const [ from, tools ] = process.argv.slice(2);
const { minify } = createRequire(path.resolve(tools) + '/')('terser');
const { builtinScriptlets } = await import(path.resolve(from, 'src/js/resources/scriptlets.js'));

const plain = name => name.replace(/\.js$/, '');
const names = {}, trusted = [], pieces = {};
for (const s of builtinScriptlets) {
    const { code } = await minify(s.fn.toString(), { compress: false, mangle: false, format: { comments: false, semicolons: true } });
    pieces[s.name] = { fn: s.fn.name, js: code, ...(s.dependencies?.length ? { needs: s.dependencies } : {}) };
    if (s.name.endsWith('.fn')) continue;
    for (const alias of s.aliases ?? []) names[plain(alias)] = s.name;
    names[plain(s.name)] = s.name;
    if (s.requiresTrust) trusted.push(s.name);
}
for (const p of Object.values(pieces)) for (const need of p.needs ?? []) if (!pieces[need]) throw new Error(`missing ${need}`);

const commit = execFileSync('git', [ '-C', from, 'rev-parse', 'HEAD' ]).toString().trim();
const out = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../app/src/main/assets/scriptlets');
mkdirSync(out, { recursive: true });
const text = JSON.stringify({
    about: `uBlock Origin's scriptlets, Copyright (C) Raymond Hill, GPL-3.0-or-later. Source: https://github.com/gorhill/uBlock/tree/${commit}/src/js/resources`,
    names, trusted, pieces,
});
writeFileSync(path.join(out, 'ubo.json'), text + '\n');
console.log(`${Object.keys(names).length} names, ${Object.keys(pieces).length} pieces, ${text.length} characters`);
