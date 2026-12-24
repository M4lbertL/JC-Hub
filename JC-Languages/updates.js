'use strict';
// Only app files live in Cache Storage. Progress remains in localStorage.
(() => {
if (window.JCUpdatesStarted || !('serviceWorker' in navigator) || location.protocol === 'file:') return;
  window.JCUpdatesStarted = true;
  const alreadyControlled = !!navigator.serviceWorker.controller;
  let reloadStarted = false;
  navigator.serviceWorker.addEventListener('controllerchange', () => {
    // Upgrade an already open, controlled shell once. First installs need no reload.
    if (alreadyControlled && !reloadStarted) {
      reloadStarted = true;
      location.reload();
    }
  });
  navigator.serviceWorker.register('./sw.js', {updateViaCache:'none'}).catch(() => {});
})();
