package app.cookies.browser.grabber

/**
 * Run on demand in the page's main frame. Collects every picture (including srcset,
 * <picture>, lazy-load attributes, CSS backgrounds, video posters and social preview
 * images), every video and audio source, and every link to a downloadable file.
 * Returns a JSON string of [{u, k, w, h, l, p?, f?}], where p is a video's poster and f the file
 * format a download button names ("epub" for a button saying "EPUB, 545 KB").
 */
object GrabScript {
    val SCAN = """
(function () {
  var out = [], seen = {};
  var fileRe = /\.(jpe?g|png|gif|webp|avif|bmp|svg|heic|jfif|mp4|m4v|webm|mkv|mov|3gp|avi|flv|ogv|mp3|m4a|aac|ogg|oga|opus|wav|flac|weba|m3u8|pdf|zip|rar|7z|tar|gz|tgz|xz|bz2|apk|apks|xapk|exe|msi|dmg|deb|iso|docx?|xlsx?|pptx?|odt|ods|epub|mobi|azw3?|kfx|fb2|djvu?|cbz|cbr|lit|prc|csv|txt|rtf|torrent|srt|vtt)$/i;
  // A download button whose address doesn't name the file ("/dl/abc123", "?download=1"): its text
  // names the format, with a size or the word "download", or the address looks like a download.
  var fmtRe = /(^|[^a-z0-9])(epub|pdf|mobi|azw3|azw|kfx|fb2|djvu|cbz|cbr|lit|prc|docx|doc|rtf|odt|txt|zip|rar|7z|apk|xapk|mp3|m4a|flac|mp4|mkv|torrent)(?![a-z0-9])/i;
  var sizeRe = /\d+(?:[.,]\d+)?\s?(?:[kmgt]i?b|bytes|[кмг]б)(?![a-z])/i;
  var dlRe = /(^|\/)(dl|download|downloads|get|getfile|file|files|attachment|attachments|fetch)(\/|$|\?)|[?&](download|dl|attachment|get)=/i;
  function namedFormat(a, url) {
    var text = (a.textContent || '').replace(/\s+/g, ' ').trim();
    var label = (text + ' ' + (a.title || '') + ' ' + (a.getAttribute('aria-label') || '')).trim();
    if (!label || label.length > 80) return null;
    var m = fmtRe.exec(label);
    if (!m) return null;
    var where = url.pathname + url.search;
    if (sizeRe.test(label) || dlRe.test(where) || /download|скачать|descargar|télécharger|herunterladen|baixar|scarica/i.test(label + ' ' + (a.className || ''))) return m[2].toLowerCase();
    return null;
  }
  function abs(u) { try { return new URL(u, document.baseURI).href; } catch (e) { return null; } }
  var g = '';
  // Picture search: the link around a preview, a note on it or what the page knows of it names the full-size picture.
  function fullSize(im) {
    try {
      if (/(^|\.)duckduckgo\.com$/.test(location.hostname) && (im.currentSrc || im.src || '').indexOf('/iu/') > 0) {
        for (var own in im) if (own.indexOf('__reactFiber$') === 0) {
          for (var f = im[own], d = 0; f && d < 10; d++, f = f.return) {
            var r = f.memoizedProps && f.memoizedProps.image;
            if (r && /^https?:/i.test(r.image || '')) return {u: r.image, w: r.width > 0 ? +r.width : 0, h: r.height > 0 ? +r.height : 0};
          }
          break;
        }
      }
      var a = im.closest && im.closest('a[href], [m]');
      if (!a) return null;
      var q = a.href ? new URL(a.href, document.baseURI).searchParams : null, keys = ['imgurl', 'mediaurl', 'img_url'];
      for (var n = 0; q && n < keys.length; n++) if (/^https?:/i.test(q.get(keys[n]) || '')) return {u: q.get(keys[n])};
      var note = (im.closest('[m]') || a).getAttribute('m');
      if (note && note.length < 6000) { var u = JSON.parse(note).murl; if (/^https?:/i.test(u || '')) return {u: u}; }
    } catch (e) {}
    return null;
  }
  function add(u, k, w, h, label, poster, format, original) {
    if (!u || typeof u !== 'string') return;
    u = abs(u.trim());
    if (!u || !/^https?:/i.test(u)) return;
    var key = u.split('#')[0];
    if (seen[key]) {
      var prior = seen[key];
      if (prior.k === k) {
        if (w && !prior.w) prior.w = w;
        if (h && !prior.h) prior.h = h;
        if (g && !prior.g) prior.g = g;
      }
      return;
    }
    var o = {u: u, k: k, w: w || 0, h: h || 0, l: (label || '').replace(/\s+/g, ' ').trim().slice(0, 120)};
    if (poster) { var p = abs(poster); if (p && /^https?:/i.test(p)) o.p = p; }
    if (format) o.f = format;
    if (g) o.g = g;
    if (original) o.o = 1;
    seen[key] = o;
    out.push(o);
  }
  function best(srcset) {
    if (!srcset) return null;
    var pick = null, score = -1;
    srcset.split(/,\s+(?=[^,\s])/).forEach(function (part) {
      var bits = part.trim().split(/\s+/);
      if (!bits[0]) return;
      var d = bits[1] || '1x', v = parseFloat(d) || 1;
      if (d.slice(-1) !== 'w') v = v * 1000;
      if (v > score) { score = v; pick = bits[0]; }
    });
    return pick;
  }
  function imageSet(srcset, label) {
    (srcset || '').split(/,\s+(?=[^,\s])/).slice(0, 8).forEach(function (part) {
      var bits = part.trim().split(/\s+/);
      var w = /^\d{2,5}w$/.test(bits[1] || '') ? parseInt(bits[1], 10) : 0;
      add(bits[0], 'image', w, 0, label);
    });
  }
  function lazy(el) {
    return el.getAttribute('data-src') || el.getAttribute('data-original') || el.getAttribute('data-lazy-src') ||
      el.getAttribute('data-url') || el.getAttribute('data-full') || best(el.getAttribute('data-srcset'));
  }
  try {
    var imgs = document.images;
    for (var i = 0; i < imgs.length && i < 2000; i++) {
      var im = imgs[i];
      var src = best(im.getAttribute('srcset')) || lazy(im) || im.currentSrc || im.src;
      // naturalWidth is only the file's real size when no srcset rescaled it and it's the file we report.
      var exact = !im.getAttribute('srcset') && src && abs(src) === im.currentSrc;
      // The same picture in its other sizes and formats (srcset, <picture>, the one shown): one thing.
      g = 'i' + i;
      add(src, 'image', exact ? im.naturalWidth : 0, exact ? im.naturalHeight : 0, im.alt || im.title);
      if (im.currentSrc && abs(im.currentSrc) !== abs(src)) add(im.currentSrc, 'image', im.naturalWidth, im.naturalHeight, im.alt || im.title);
      if (im.getAttribute('src')) add(im.getAttribute('src'), 'image', 0, 0, im.alt || im.title);
      imageSet(im.getAttribute('srcset') || im.getAttribute('data-srcset'), im.alt || im.title);
      var pic = im.parentElement && im.parentElement.tagName === 'PICTURE' ? im.parentElement : null;
      if (pic) pic.querySelectorAll('source').forEach(function (s) { imageSet(s.getAttribute('srcset') || s.getAttribute('data-srcset'), im.alt || ''); });
      var full = fullSize(im), shownAs = im.currentSrc || im.src;
      if (full && /^https?:/i.test(shownAs || '')) add(full.u, 'image', full.w || 0, full.h || 0, im.alt || im.title, shownAs, null, true);
      g = '';
      var link = im.closest && im.closest('a[href]');
      if (link && fileRe.test(new URL(link.href, document.baseURI).pathname)) add(link.href, 'image', 0, 0, im.alt);
    }
    document.querySelectorAll('picture source[srcset], source[data-srcset]').forEach(function (s) {
      if (s.parentElement && s.parentElement.tagName === 'PICTURE') add(best(s.getAttribute('srcset') || s.getAttribute('data-srcset')), 'image', 0, 0, '');
    });
    document.querySelectorAll('video').forEach(function (v, n) {
      if (v.mediaKeys) return; // protected (DRM)
      g = 'v' + n;
      add(v.currentSrc || v.src, 'video', v.videoWidth, v.videoHeight, document.title, v.poster);
      v.querySelectorAll('source').forEach(function (s) {
        var res = s.getAttribute && (s.getAttribute('res') || s.getAttribute('data-res') || s.getAttribute('label'));
        var match = /(?:^|\s)(\d{3,4})p?(?:\s|$)/i.exec(res || '');
        add(s.src, 'video', 0, match ? +match[1] : 0, document.title, v.poster);
      });
      g = '';
      if (v.poster) add(v.poster, 'image', 0, 0, 'Video poster');
    });
    document.querySelectorAll('audio').forEach(function (a, n) {
      if (a.mediaKeys) return;
      g = 'a' + n;
      add(a.currentSrc || a.src, 'audio', 0, 0, document.title);
      a.querySelectorAll('source').forEach(function (s) { add(s.src, 'audio', 0, 0, document.title); });
      g = '';
    });
    document.querySelectorAll('meta[property="og:image"], meta[property="og:image:url"], meta[name="twitter:image"], meta[property="og:image:secure_url"]').forEach(function (m) {
      add(m.content, 'meta-image', 0, 0, 'Preview image');
    });
    document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]').forEach(function (m) {
      add(m.content, 'video', 0, 0, document.title);
    });
    document.querySelectorAll('meta[property="og:audio"], meta[property="og:audio:url"]').forEach(function (m) {
      add(m.content, 'audio', 0, 0, document.title);
    });
    var links = document.querySelectorAll('a[href]');
    for (var j = 0; j < links.length && j < 5000; j++) {
      var a = links[j], url = null;
      try { url = new URL(a.href, document.baseURI); } catch (e) { continue; }
      if (!/^https?:$/.test(url.protocol)) continue;
      var fmt = namedFormat(a, url);
      if (fileRe.test(url.pathname)) add(a.href, 'link', 0, 0, a.textContent || a.title || a.getAttribute('aria-label'));
      else if (a.hasAttribute('download')) add(a.href, 'file', 0, 0, a.getAttribute('download') || a.textContent || a.title, null, fmt);
      else if (fmt) add(a.href, 'file', 0, 0, a.textContent || a.title || a.getAttribute('aria-label'), null, fmt);
    }
    var all = document.querySelectorAll('body *');
    for (var k = 0; k < all.length && k < 6000; k++) {
      var el = all[k];
      if (el.offsetWidth * el.offsetHeight < 2500) continue;
      var bg = getComputedStyle(el).backgroundImage;
      if (!bg || bg === 'none') continue;
      var re = /url\(["']?([^"')]+)["']?\)/g, m2;
      while ((m2 = re.exec(bg))) add(m2[1], 'bg', 0, 0, el.getAttribute('aria-label') || '');
    }
  } catch (e) {}
  return JSON.stringify(out.slice(0, 1500));
})()
""".trimIndent()
}
