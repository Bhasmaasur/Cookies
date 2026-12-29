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
    // A piece of a file comes bare, "dlc:<id>:<base64>": as JSON it was copied and read through a few times more.
    postMessage: (m) => {
      const at = m.startsWith('dlc:') ? m.indexOf(':', 4) : 0;
      posted.push(at ? { t: 'dlc', id: m.slice(4, at), d: m.slice(at + 1) } : JSON.parse(m));
    },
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
  let got = await receive(p, 'a1');
  results.fileArrivesWhole = Buffer.compare(got.data, Buffer.from(book)) === 0 && got.end.t === 'dle';
  results.headerSaysWhatItIs = got.head.ty === 'application/epub+zip' && got.head.l === book.length && /Yesteryear\.epub/.test(got.head.cd);
  results.inLargePieces = got.pieces === 3;
  results.withTheBrowsersCookies = p.fetches[0].opts.credentials === 'include' && p.fetches[0].opts.redirect === 'follow';

  // A few pieces are on their way at once, so the page needn't stand still for each answer; never more than that, or a file
  // that comes in faster than it's saved would fill the memory.
  const film = new Uint8Array(4000000).map((_, i) => (i * 13 + 5) & 255);
  const sentPieces = () => p.posted.filter((m) => m.t === 'dlc').length;
  /** Until nothing more has come for a while (jsdom takes its time over base64). */
  const quiet = async () => { for (let n = -1; n !== p.posted.length;) { n = p.posted.length; await wait(250); } };
  p = page(async () => new Response(streamOf(film, 100000)));
  p.tell('dlget:' + JSON.stringify({ id: 'a2', u: 'https://books.example/dl/film' }));
  await quiet();
  results.fourPiecesAhead = sentPieces() === 4;
  p.tell('dlack:a2');
  await quiet();
  results.oneMoreForEachAnswer = sentPieces() === 5;
  const early = p.posted.length;
  p.tell('dlack:other'); await quiet();
  results.anothersAnswerDoesntCount = p.posted.length === early;
  got = await receive(p, 'a2');
  results.longFileArrivesWhole = Buffer.compare(got.data, Buffer.from(film)) === 0 && got.end.t === 'dle';

  // Given up half way: the page stops fetching it, and what's fetched next isn't touched by it.
  let closed = 0;
  const endless = () => new ReadableStream({ pull(c) { c.enqueue(new Uint8Array(100000)); }, cancel() { closed++; } });
  p = page(async (u) => new Response(/film/.test(u) ? endless() : streamOf(book, 100000)));
  p.tell('dlget:' + JSON.stringify({ id: 'a3', u: 'https://books.example/dl/film' }));
  await quiet();
  p.tell('dlstop:a3');
  await quiet();
  results.stopClosesTheConnection = closed === 1;
  const after = sentPieces();
  p.tell('dlack:a3'); await quiet();
  results.stoppedMeansNoMorePieces = sentPieces() === after;
  p.tell('dlget:' + JSON.stringify({ id: 'a4', u: 'https://books.example/dl/abc' }));
  got = await receive(p, 'a4');
  results.nextOneStillWorks = Buffer.compare(got.data, Buffer.from(book)) === 0;
  // Before the site has even answered.
  let answer;
  p = page(() => new Promise((r) => { answer = r; }));
  p.tell('dlget:' + JSON.stringify({ id: 'a5', u: 'https://books.example/dl/film' }));
  p.tell('dlstop:a5');
  answer(new Response(endless()));
  await quiet();
  results.stoppedBeforeTheAnswer = closed === 2 && sentPieces() === 0;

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
