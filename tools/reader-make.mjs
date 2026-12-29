// Packs Mozilla's Readability (Apache-2.0, https://github.com/mozilla/readability), which finds the article on a page, into the
// file Cookies' reading view uses. Nothing in it is changed; only comments and spare blanks go.
//   npm i @mozilla/readability terser   (in a folder of its own)
//   node reader-make.mjs /path/to/that/folder
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const from = path.resolve(process.argv[2]) + '/';
const need = createRequire(from);
const { minify } = need('terser');
const at = path.join(from, 'node_modules/@mozilla/readability/');
const out = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../app/src/main/assets/reader/');
const head = `/* Mozilla Readability ${JSON.parse(readFileSync(at + 'package.json')).version}, Copyright (c) 2010 Arc90 Inc, Apache License 2.0, https://github.com/mozilla/readability */\n`;
for (const [name, file] of [['readability.js', 'Readability.js'], ['readerable.js', 'Readability-readerable.js']]) {
  const { code } = await minify(readFileSync(at + file, 'utf8'), { compress: false, mangle: false, format: { comments: false } });
  writeFileSync(path.join(out, name), head + code + '\n');
  console.log(name, code.length);
}
