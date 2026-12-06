/* Content script Firefox : répond à browser.tabs.sendMessage via runtime.onMessage. */
(function () {
  if (window.__vibeInspectorInstalled) { return; }
  window.__vibeInspectorInstalled = true;

  browser.runtime.onMessage.addListener(function (msg) {
    if (msg && msg.type === 'page-inspector:collect') {
      return Promise.resolve({
        words: (document.body && document.body.innerText || '').split(/\s+/).filter(Boolean).length,
        links: document.querySelectorAll('a[href]').length,
        images: document.querySelectorAll('img').length
      });
    }
    return Promise.resolve(undefined);
  });
})();
