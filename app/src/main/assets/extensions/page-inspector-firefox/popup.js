/* Popup Firefox WebExtensions : utilise browser.* (promesses) et browser.tabs.sendMessage. */
async function main() {
  const wordsEl = document.getElementById('words');
  const linksEl = document.getElementById('links');
  const imagesEl = document.getElementById('images');
  const titleEl = document.getElementById('title');
  const statusEl = document.getElementById('status');

  const tabs = await browser.tabs.query({ active: true });
  const active = tabs && tabs[0];

  try {
    const stats = await browser.tabs.sendMessage(active ? active.id : 1, { type: 'page-inspector:collect' });
    wordsEl.textContent = stats && stats.words !== undefined ? String(stats.words) : '?';
    linksEl.textContent = stats && stats.links !== undefined ? String(stats.links) : '?';
    imagesEl.textContent = stats && stats.images !== undefined ? String(stats.images) : '?';
    titleEl.textContent = (active && active.title) || document.title || '?';
  } catch (error) {
    statusEl.textContent = 'Page non analysable (about:blank ?)';
  }

  document.getElementById('save').addEventListener('click', async () => {
    await browser.storage.local.set({
      lastReport: {
        url: active ? active.url : '',
        words: wordsEl.textContent,
        links: linksEl.textContent,
        images: imagesEl.textContent,
        at: Date.now()
      }
    });
    statusEl.textContent = 'Rapport enregistré (storage.local)';
  });
}

main();
