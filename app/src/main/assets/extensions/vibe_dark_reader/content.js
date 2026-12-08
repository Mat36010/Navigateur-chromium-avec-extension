(function() {
  if (window.__vibeDarkReader) return;
  window.__vibeDarkReader = true;

  var STYLE_ID = 'vibe-dark-reader-style';

  function buildCss(strength) {
    var filter = 'invert(' + (strength / 100) + ') hue-rotate(180deg)';
    return [
      'html {',
      '  filter: ' + filter + ' !important;',
      '  background: #ffffff !important;',
      '}',
      'img, video, picture, canvas, svg, iframe {',
      '  filter: invert(1) hue-rotate(180deg) !important;',
      '}'
    ].join('\n');
  }

  function apply(settings) {
    var enabled = settings.enabled !== false;
    var strength = settings.strength || 85;
    var existing = document.getElementById(STYLE_ID);
    if (enabled) {
      if (!existing) {
        existing = document.createElement('style');
        existing.id = STYLE_ID;
        (document.head || document.documentElement).appendChild(existing);
      }
      existing.textContent = buildCss(strength);
    } else if (existing) {
      existing.remove();
    }
  }

  chrome.storage.local.get({ enabled: true, strength: 85 }, apply);

  chrome.runtime.onMessage.addListener(function(message) {
    if (!message || !message.cmd) return;
    if (message.cmd === 'setEnabled' || message.cmd === 'setStrength') {
      chrome.storage.local.get({ enabled: true, strength: 85 }, apply);
    }
  });
})();
