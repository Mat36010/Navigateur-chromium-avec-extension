/* Popup Chrome MV3 : utilise chrome.storage.local (callback) via le bridge VibeChrome. */
var stateEl = document.getElementById('state');
var toggleBtn = document.getElementById('toggle');

function render(enabled) {
  stateEl.textContent = enabled ? 'Mode sombre actif sur les pages' : 'Mode sombre désactivé';
  toggleBtn.textContent = enabled ? 'Désactiver le mode sombre' : 'Activer le mode sombre';
  toggleBtn.className = enabled ? 'on' : 'off';
}

chrome.storage.local.get({ darkEnabled: false }, function (result) {
  render(result && result.darkEnabled);
});

toggleBtn.addEventListener('click', function () {
  chrome.storage.local.get({ darkEnabled: false }, function (result) {
    var next = !(result && result.darkEnabled);
    chrome.storage.local.set({ darkEnabled: next }, function () {
      render(next);
      chrome.runtime.sendMessage({ type: 'dark-mode-changed', enabled: next });
    });
  });
});
