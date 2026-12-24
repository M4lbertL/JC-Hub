'use strict';
// Kept separate from the journey save: changing appearance never rewrites progress.
(() => {
  if (window.JCTheme) return;
  const key = 'jc-languages-theme-v1';
  const valid = value => ['dark', 'light', 'system'].includes(value);
  const media = window.matchMedia?.('(prefers-color-scheme: dark)');
  let choice = 'dark';
  try { const saved = localStorage.getItem(key); if (valid(saved)) choice = saved; } catch {}
  function apply() {
    const theme = choice === 'system' ? (media?.matches ? 'dark' : 'light') : choice;
    document.documentElement.dataset.theme = theme;
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.content = theme === 'dark' ? '#101a24' : '#edf3f7';
    window.dispatchEvent(new Event('jc-theme-change'));
  }
  window.JCTheme = {
    get choice() { return choice; },
    set(value) {
      if (!valid(value)) return false;
      choice = value;
      apply();
      try { localStorage.setItem(key, value); return true; } catch { return false; }
    }
  };
  media?.addEventListener('change', () => { if (choice === 'system') apply(); });
  window.addEventListener('storage', event => {
    if (event.key === key || event.key === null) {
      choice = valid(event.newValue) ? event.newValue : 'dark';
      apply();
    }
  });
  apply();
})();
