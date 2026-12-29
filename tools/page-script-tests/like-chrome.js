// What Chrome has and jsdom leaves out: the lists' scriptlets look these up before they do anything.
module.exports = function likeChrome(w) {
  for (const k of ['Request', 'Response', 'Headers', 'structuredClone', 'ReadableStream', 'TextEncoder', 'TextDecoder'])
    if (!w[k]) w[k] = globalThis[k];
  // jsdom's own objects come from outside the page: there they are no `Object` of its.
  Object.defineProperty(w.Object, Symbol.hasInstance, { value: (x) => x !== null && (typeof x === 'object' || typeof x === 'function') });
  if (!w.fetch) w.fetch = () => Promise.reject(new TypeError('no network here'));
};
