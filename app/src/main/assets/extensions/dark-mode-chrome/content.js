/* Content script MV3 : applique un filtre sombre selon chrome.storage.local. */
(function () {
  if (window.__vibeDarkModeInstalled) { return; }
  window.__vibeDarkModeInstalled = true;

  function apply(enabled) {
    var existing = document.getElementById('vibe-dark-filter');
    if (enabled) {
      if (!existing) {
        var overlay = document.createElement('div');
        overlay.id = 'vibe-dark-filter';
        overlay.style.position = 'fixed';
        overlay.style.inset = '0';
        overlay.style.pointerEvents = 'none';
        overlay.style.zIndex = '2147483646';
        overlay.style.background = 'rgba(10, 12, 18, 0.45)';
        (document.body || document.documentElement).appendChild(overlay);
      }
    } else if (existing) {
      existing.remove();
    }
  }

  chrome.storage.local.get({ darkEnabled: false }, function (result) {
    apply(result && result.darkEnabled);
  });

  chrome.runtime.onMessage.addListener(function (msg) {
    if (msg && msg.type === 'dark-mode-changed') {
      apply(msg.enabled);
    }
  });
})();
