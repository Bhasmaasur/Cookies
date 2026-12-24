// Runs the Grabber's page scan in jsdom on a library-style book page and checks which links it lists.
// Usage: node grabber-test.js ../../app/build/cookies-grab-scan.js
const fs = require('fs');
const { JSDOM } = require('jsdom');
const scan = fs.readFileSync(process.argv[2], 'utf8');

const dom = new JSDOM(`<!doctype html><html><head><title>Yesteryear | Caro Claire Burke | Library</title></head><body>
  <img src="/covers/yesteryear.jpg" alt="Yesteryear">
  <a class="btn btn-primary readOnline" href="/read/abc">Read Online</a>
  <a class="btn addDownloadedBook" href="/dl/d5g6bQlQqB/x1"><i class="icon-download"></i>
    <span class="book-property__extension">epub</span>, 545 KB</a>
  <div class="dropdown-menu" style="display:none">
    <a href="/dl/d5g6bQlQqB/x1?convertedTo=pdf">PDF</a>
    <a href="/dl/d5g6bQlQqB/x1?convertedTo=mobi">MOBI</a>
  </div>
  <a href="/send?to=kindle">Send to Kindle</a>
  <a href="/blog/what-is-epub">What is EPUB?</a>
  <a href="/guides/pdf">PDF guide</a>
  <a href="/files/sample.pdf">Sample chapter</a>
  <a href="/download/77" title="Download FB2">FB2</a>
  <a href="javascript:void(0)">EPUB, 1 MB</a>
  <picture><source type="image/avif" srcset="/img/hero.avif 1x, /img/hero@2x.avif 2x"><source type="image/webp" srcset="/img/hero.webp">
    <img src="/img/hero.jpg" srcset="/img/hero-800.jpg 800w, /img/hero-1600.jpg 1600w" alt="Hero"></picture>
  <img src="/img/other.jpg" alt="Other">
  <video poster="/img/poster.jpg"><source src="/v/clip.webm" type="video/webm"><source src="/v/clip.mp4" label="1080p" type="video/mp4"></video>
</body></html>`, { runScripts: 'outside-only', pretendToBeVisual: true, url: 'https://books.example/book/abc' });

const out = JSON.parse(dom.window.eval(scan));
const byUrl = Object.fromEntries(out.map((o) => [o.u.replace('https://books.example', ''), o]));
const results = {
  declaredWidths: byUrl['/img/hero-800.jpg']?.w === 800 && byUrl['/img/hero-1600.jpg']?.w === 1600,
  declaredHeight: byUrl['/v/clip.mp4']?.h === 1080,
  buttonFound: byUrl['/dl/d5g6bQlQqB/x1'] && byUrl['/dl/d5g6bQlQqB/x1'].k === 'file' && byUrl['/dl/d5g6bQlQqB/x1'].f === 'epub',
  buttonLabelKept: byUrl['/dl/d5g6bQlQqB/x1'] && /545 KB/.test(byUrl['/dl/d5g6bQlQqB/x1'].l),
  hiddenFormatsFound: byUrl['/dl/d5g6bQlQqB/x1?convertedTo=pdf']?.f === 'pdf' && byUrl['/dl/d5g6bQlQqB/x1?convertedTo=mobi']?.f === 'mobi',
  downloadAddressFound: byUrl['/download/77']?.f === 'fb2',
  plainFileLinkAsBefore: byUrl['/files/sample.pdf']?.k === 'link' && !byUrl['/files/sample.pdf'].f,
  articlesIgnored: !byUrl['/blog/what-is-epub'] && !byUrl['/guides/pdf'],
  otherButtonsIgnored: !byUrl['/read/abc'] && !byUrl['/send?to=kindle'],
  scriptLinksIgnored: !out.some((o) => /^javascript:/.test(o.u)),
  coverStillFound: !!byUrl['/covers/yesteryear.jpg'],
  // A picture's sizes and formats, and a video's sources, are marked as one thing each.
  pictureCopiesTogether: (() => {
    const g = byUrl['/img/hero-1600.jpg']?.g;
    return !!g && ['/img/hero.jpg', '/img/hero@2x.avif', '/img/hero.webp'].every((u) => byUrl[u]?.g === g) && byUrl['/img/other.jpg']?.g !== g;
  })(),
  videoSourcesTogether: !!byUrl['/v/clip.webm']?.g && byUrl['/v/clip.webm'].g === byUrl['/v/clip.mp4']?.g,
  posterIsItsOwnThing: byUrl['/img/poster.jpg'] && !byUrl['/img/poster.jpg'].g,
};
for (const [k, ok] of Object.entries(results)) console.log((ok ? 'PASS ' : 'FAIL ') + k);
const failed = Object.values(results).filter((v) => !v).length;
console.log(`${Object.keys(results).length - failed}/${Object.keys(results).length} passed`);
process.exit(failed ? 1 : 0);
