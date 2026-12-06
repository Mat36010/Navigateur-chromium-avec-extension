(function() {
  if (window.__vibePageAnalyzer) return;
  window.__vibePageAnalyzer = true;

  var BAD_SELECTORS = [
    '[id*="banner-ad"]', '[class*="advert"]', '[class*="promo-banner"]',
    'aside[class*="promo"]', '[aria-hidden="true"][data-overlay]'
  ];

  function computeStats() {
    var text = (document.body && document.body.innerText) || '';
    var words = text.split(/\s+/).filter(function(w) { return w.length > 0; }).length;
    var links = document.querySelectorAll('a[href]').length;
    var images = document.querySelectorAll('img').length;
    return { words: words, links: links, images: images };
  }

  function clean() {
    var removed = 0;
    BAD_SELECTORS.forEach(function(selector) {
      try {
        document.querySelectorAll(selector).forEach(function(el) {
          el.remove();
          removed += 1;
        });
      } catch (e) {}
    });
    return { removed: removed };
  }

  if (typeof browser !== 'undefined' && browser.runtime && browser.runtime.onMessage) {
    browser.runtime.onMessage.addListener(function(message) {
      if (!message || !message.cmd) return Promise.resolve(null);
      if (message.cmd === 'stats') {
        return Promise.resolve(computeStats());
      }
      if (message.cmd === 'clean') {
        return Promise.resolve(clean());
      }
      return Promise.resolve(null);
    });
  } else if (typeof chrome !== 'undefined' && chrome.runtime && chrome.runtime.onMessage) {
    chrome.runtime.onMessage.addListener(function(message, sender, sendResponse) {
      if (!message || !message.cmd) return;
      if (message.cmd === 'stats') sendResponse(computeStats());
      if (message.cmd === 'clean') sendResponse(clean());
    });
  }
})();
