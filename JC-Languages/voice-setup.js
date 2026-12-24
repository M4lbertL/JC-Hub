'use strict';
// Voice packages belong to the operating system. Never claim an installation
// succeeded until the browser actually exposes a Korean voice.
(() => {
  if (window.JCVoices) return;
  const support = 'https://support.microsoft.com/en-us/accessibility/windows/narrator/appendix-a-supported-languages-and-voices';
  function refresh() {
    const status = document.querySelector('#voice-status');
    if (!status) return;
    const speech = window.speechSynthesis;
    const korean = speech?.getVoices().filter(v => /^ko([-_]|$)/i.test(v.lang)) || [];
    status.textContent = !speech ? 'Speech playback is unavailable in this browser. Try a browser that supports device voices.'
      : korean.length ? 'Ready: ' + korean.map(v => v.name).join(', ')
      : 'Korean voice not available to this browser yet. Install it below, then check again.';
  }
  window.JCVoices = {
    markup() {
      const windows = /Win/i.test(navigator.platform || navigator.userAgent || '');
      return `<section class="panel settings-block" id="voice-setup"><h2 tabindex="-1" id="voice-heading">Korean audio voice setup</h2><p id="voice-status" role="status" aria-live="polite"></p>
        <div class="settings-buttons">${windows ? '<a class="button-link primary" href="ms-settings:speech">Install Korean voice (Windows)</a>' : ''}<button data-voice-action="refresh">Check for Korean voice</button></div>
        <p class="voice-help">${windows ? 'The install button opens Windows Settings. This website cannot install system voices itself.' : 'Install a Korean text-to-speech voice through your device settings. This website cannot install system voices itself.'}</p>
        <ol class="voice-steps"><li>On Windows, open <strong>Settings → Time &amp; language → Speech</strong>.</li><li>Under <strong>Manage voices</strong>, select <strong>Add voices</strong>, choose <strong>Korean</strong>, and select <strong>Add</strong>.</li><li>Wait for the download to finish. Return here and select <strong>Check for Korean voice</strong>. If it is still missing, fully close and reopen the browser, then test Korean audio.</li></ol>
        <p>You can keep learning while the voice downloads. Installing a voice does not change your study progress. Only voices exposed by your browser can be used here.</p>
        <a class="help-link" href="${support}" target="_blank" rel="noopener noreferrer">Microsoft voice installation instructions ↗</a></section>`;
    },
    refresh,
    open() {
      route('settings');
      document.querySelector('#voice-heading')?.focus();
      document.querySelector('#voice-setup')?.scrollIntoView({block:'start'});
    }
  };
  window.speechSynthesis?.addEventListener('voiceschanged', refresh);
  window.addEventListener('focus', refresh);
  document.addEventListener('click', event => {
    if (event.target.closest('[data-voice-action="refresh"]')) refresh();
  });
})();
