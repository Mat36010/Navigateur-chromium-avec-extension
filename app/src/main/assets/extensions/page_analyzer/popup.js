var wordsEl = document.getElementById('words');
var linksEl = document.getElementById('links');
var imagesEl = document.getElementById('images');
var cleanBtn = document.getElementById('clean');
var noteEl = document.getElementById('note');

browser.tabs.query({ active: true, currentWindow: true }).then(function(tabs) {
  if (!tabs || tabs.length === 0) return;
  var tabId = tabs[0].id;
  refresh(tabId);

  cleanBtn.addEventListener('click', function() {
    browser.tabs.sendMessage(tabId, { cmd: 'clean' }).then(function() {
      noteEl.textContent = 'Page nettoyée !';
      return refresh(tabId);
    });
  });
});

function refresh(tabId) {
  return browser.tabs.sendMessage(tabId, { cmd: 'stats' }).then(function(stats) {
    if (!stats) {
      noteEl.textContent = 'Ouvrez une page web pour analyser.';
      return;
    }
    wordsEl.textContent = String(stats.words);
    linksEl.textContent = String(stats.links);
    imagesEl.textContent = String(stats.images);
    noteEl.textContent = '';
  });
}
