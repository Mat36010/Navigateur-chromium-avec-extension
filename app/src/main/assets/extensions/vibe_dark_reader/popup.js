var enabledEl = document.getElementById('enabled');
var strengthEl = document.getElementById('strength');
var statusEl = document.getElementById('status');

function render(settings) {
  enabledEl.checked = settings.enabled !== false;
  strengthEl.value = settings.strength || 85;
  statusEl.textContent = enabledEl.checked
    ? 'Mode sombre actif (' + strengthEl.value + '%)'
    : 'Mode sombre désactivé';
}

chrome.storage.local.get({ enabled: true, strength: 85 }, function(settings) {
  render(settings);
});

enabledEl.addEventListener('change', function() {
  chrome.storage.local.set({ enabled: enabledEl.checked }, function() {
    chrome.tabs.query({ active: true, currentWindow: true }, function(tabs) {
      if (tabs && tabs.length > 0) {
        chrome.tabs.sendMessage(tabs[0].id, {
          cmd: 'setEnabled',
          enabled: enabledEl.checked,
          strength: Number(strengthEl.value)
        });
      }
    });
    chrome.storage.local.get({ enabled: true, strength: 85 }, render);
  });
});

strengthEl.addEventListener('change', function() {
  chrome.storage.local.set({ strength: Number(strengthEl.value) }, function() {
    chrome.tabs.query({ active: true, currentWindow: true }, function(tabs) {
      if (tabs && tabs.length > 0) {
        chrome.tabs.sendMessage(tabs[0].id, {
          cmd: 'setStrength',
          strength: Number(strengthEl.value)
        });
      }
    });
    chrome.storage.local.get({ enabled: true, strength: 85 }, render);
  });
});
