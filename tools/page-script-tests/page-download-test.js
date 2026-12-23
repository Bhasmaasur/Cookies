// Downloads through the page (PageScripts), in jsdom: the page fetches the file with its own cookies
// and hands it over in acknowledged pieces; files the page built (blob:) stay readable for the
// download after the page lets go of them.
// Usage: node page-download-test.js ../../app/build/cookies-page-script.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const script = fs.readFileSync(process.argv[2], 'utf8');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

function page(fetchImpl) {
  const dom = new JSDOM('<!doctype html><html><body></body></html>', { runScripts: 'outside-only', url: 'https://books.example/book/abc' });
  const w = dom.window;
  const posted = [], listeners = [], fetches = [];
  w['_abcdefghij'] = {
    postMessage: (m) => posted.push(JSON.parse(m)),
    addEventListener: (type, fn) => { if (type === 'message') listeners.push(fn); },
  };
  w.Blob = Blob;
  let n = 0;
  const revoked = [];
  w.URL.createObjectURL = function createObjectURL(b) { return 'blob:https://books.example/' + (++n); };
  w.__origCreate = w.URL.createObjectURL;
  w.URL.revokeObjectURL = (u) => revoked.push(u);
  w.fetch = (u, opts) => { fetches.push({ u, opts }); return fetchImpl(u, opts); };
  w.eval(script);
  const tell = (msg) => listeners.forEach((fn) => fn({ data: msg }));
  return { w, posted, tell, fetches, revoked };
}
function streamOf(bytes, chunk) {
  let at = 0;
  return new ReadableStream({ pull(c) { if (at >= bytes.length) { c.close(); return; } c.enqueue(bytes.subarray(at, at + chunk)); at += chunk; } });
}
/** Plays the app: acknowledges each piece and collects the file. */
async function receive(p, id) {
  const parts = [];
  for (let i = 0; i < 400; i++) {
    const msgs = p.posted.filter((m) => m.id === id);
    const end = msgs.find((m) => m.t === 'dle' || m.t === 'dlx');
    const pieces = msgs.filter((m) => m.t === 'dlc');
    while (parts.length < pieces.length) { parts.push(Buffer.from(pieces[parts.length].d, 'base64')); p.tell('dlack:' + id); }
    if (end) return { head: msgs.find((m) => m.t === 'dlh'), end, data: Buffer.concat(parts), pieces: pieces.length };
    await wait(5);
  }
  throw new Error('timed out');
}
const results = {};
(async () => {
  const book = new Uint8Array(700000).map((_, i) => (i * 7 + 3) & 255);
  let p = page(async () => new Response(streamOf(book, 100000), {
    headers: { 'content-type': 'application/epub+zip', 'content-length': String(book.length), 'content-disposition': 'attachment; filename="Yesteryear.epub"' },
  }));
  results.saysHello = p.posted.some((m) => m.t === 'hi');
  p.tell('dlget:' + JSON.stringify({ id: 'a1', u: 'https://books.example/dl/abc' }));
  await wait(30);
  results.waitsForEachAck = p.posted.filter((m) => m.t === 'dlc').length === 1;
  let got = await receive(p, 'a1');
  results.fileArrivesWhole = Buffer.compare(got.data, Buffer.from(book)) === 0 && got.end.t === 'dle';
  results.headerSaysWhatItIs = got.head.ty === 'application/epub+zip' && got.head.l === book.length && /Yesteryear\.epub/.test(got.head.cd);
  results.inLargePieces = got.pieces === 3;
  results.withTheBrowsersCookies = p.fetches[0].opts.credentials === 'include' && p.fetches[0].opts.redirect === 'follow';

  p = page(async () => new Response('limit', { status: 517 }));
  p.tell('dlget:' + JSON.stringify({ id: 'b1', u: 'https://books.example/dl/abc' }));
  got = await receive(p, 'b1');
  results.refusalReported = got.end.t === 'dlx' && got.end.s === 517;

  p = page(async () => { throw new TypeError('Failed to fetch'); });
  p.tell('dlget:' + JSON.stringify({ id: 'c1', u: 'https://cdn.elsewhere.net/f/1' }));
  got = await receive(p, 'c1');
  results.networkErrorReported = got.end.t === 'dlx' && /Failed to fetch/.test(got.end.e);

  p = page(async () => new Response('x'));
  p.tell('dlget:' + JSON.stringify({ id: 'd1', u: 'https://books.example/dl/form', m: 'POST', b: 'id=5&fmt=epub' }));
  await receive(p, 'd1');
  results.formsResent = p.fetches[0].opts.method === 'POST' && p.fetches[0].opts.body === 'id=5&fmt=epub';

  // A file the page built, then let go of at once (as "save" links usually do).
  p = page(async () => { throw new Error('should not fetch'); });
  const made = new Uint8Array(300000).map((_, i) => i & 255);
  const url = p.w.eval('(function(b){ var u = URL.createObjectURL(b); URL.revokeObjectURL(u); return u; })')(new Blob([made], { type: 'application/pdf' }));
  results.revokeDeferred = p.revoked.length === 0;
  p.tell('dlget:' + JSON.stringify({ id: 'e1', u: url }));
  got = await receive(p, 'e1');
  results.builtFileArrives = Buffer.compare(got.data, Buffer.from(made)) === 0 && got.head.ty === 'application/pdf' && got.head.l === made.length;
  results.builtFileNotFetched = p.fetches.length === 0;
  results.objectUrlLooksNative = p.w.URL.createObjectURL !== p.w.__origCreate &&
    p.w.eval('Function.prototype.toString.call(URL.createObjectURL)') === String(p.w.__origCreate) && p.w.URL.createObjectURL.name === 'createObjectURL';

  let failed = 0;
  for (const [k, ok] of Object.entries(results)) { console.log((ok ? 'PASS ' : 'FAIL ') + k); if (!ok) failed++; }
  console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
  process.exit(failed ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(2); });
