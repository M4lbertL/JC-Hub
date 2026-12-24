# JC Languages — Journey Studio v0.2.3

**[Open JC Languages →](https://m4lbertl.github.io/JC-Hub/JC-Languages/)**

A desktop-first, static language-learning application. Korean is active; Japanese and Mandarin remain locked. The Korean foundation contains 32 core lessons and 15 speaking lessons (60 scripted prompts), quizzes, handwriting, flashcards, spaced review, dictionary, and locally saved progress.

## Start
Open the [live web app](https://m4lbertl.github.io/JC-Hub/JC-Languages/) in your browser. No installation is required.

For local development, run `python -m http.server 8000` from the `JC-Languages` folder and open http://localhost:8000. GitHub Pages requires no build step. In Settings > Pages, choose Deploy from a branch, main, / (root), then save. The site is public; do not commit API keys, personal study backups, or private recordings.

## Release policy
The main branch is the published release. Prepare and test draft changes outside that branch; commit or push a new release only when the owner explicitly requests the commit. Preview updates privately for approval. Never include personal progress in the repository. Use the same repository for future approved releases.

## Speaking
The browser recognition mode compares recognized text, not accent or phonetic accuracy. Record and replay is a self-check. Azure grading requires a separately configured authenticated backend; see integrations/README.md. Azure access tokens are only in memory. The API key must stay on the backend. Actual microphone recognition and live Azure grading have not yet been verified end to end.

For missing Korean playback audio, open **Settings > Korean audio voice setup** and select **Install Korean voice (Windows)**. This opens Windows Speech settings; under **Manage voices > Add voices**, select **Korean** and **Add**. After the download, return and select **Check for Korean voice**. Restart the browser if it still cannot find the voice. The website cannot install system packages automatically. Follow [Microsoft's voice installation instructions](https://support.microsoft.com/en-us/accessibility/windows/narrator/appendix-a-supported-languages-and-voices) for details. The app reports readiness only when the browser exposes a Korean voice.

## Saves
Study progress belongs to the current browser's origin. Export a progress backup from the private preview and import it into the GitHub Pages site to transfer existing progress. Automatic cross-device synchronization is not implemented.

## Tests
Run `node tests/core.test.cjs` and `node tests/azure.test.mjs`. The Azure test uses mocked provider responses.

The published `app.js` includes its theme, voice setup, and update helpers so it also works with older cached HTML. Edit `app-core.js`, `theme.js`, `voice-setup.js`, or `updates.js`, then run `node scripts/build-app.cjs`. Run `node scripts/build-app.cjs --check` to verify that the published entry point matches its sources. The early theme script in HTML is optional for functionality and avoids a light flash.

For real browser checks, install `npm install --no-save playwright@1.66.1 @axe-core/playwright@4.14.1`, then run `node tests/browser.test.cjs`. The test uses installed Chrome with a temporary profile and local server. Set `BROWSER_CHANNEL=msedge` to use installed Edge. Set `TEST_OUTPUT_DIR` to save screenshots. No personal browser data or hosted site is used. See TEST-REPORT.md for results.

Run `node tests/upgrade.test.cjs` from a Git checkout containing the original release `49ca409`. It uses the original app and a simulated stale HTTP/edge cache to verify both service-worker upgrades and recovery-link upgrades, exact save preservation, offline use, and voice setup status with mocked voices. It never opens Windows Settings or downloads system voices.

Run `node tests/navigation.test.cjs` from the same checkout to test the actual original cached HTML with current scripts: sidebar/avatar Settings clicks, repeated navigation, direct hash entry, back/forward, reload, and unchanged saved progress.

## Appearance
Settings > Appearance offers Dark (default), Light, and System. System follows device appearance changes. The preference loads before the stylesheet to avoid a light flash and works offline. It is stored under `jc-languages-theme-v1`, separately from `jc-languages-journey-v1`; theme changes, progress imports, and progress resets do not mix these values. A blocked browser storage warning explains when a theme choice cannot survive closing the page.

Completed lessons and scores, review schedules, handwriting repetitions, speaking attempts, XP, active days, romanization preference, and the last lesson ID retain their existing save format. Reload and new-tab restoration are covered by browser tests using synthetic legacy saves. Unfinished quiz answers and unrecorded drawing strokes remain temporary session state. Progress stays specific to the browser origin; the local preview does not read or change GitHub Pages saves.

If Appearance is missing in an older cached app, [load the latest Settings](https://m4lbertl.github.io/JC-Hub/JC-Languages/?v=0.2.3#settings). This bypasses a stale app shell without changing the origin or clearing saved progress. Release assets use versioned URLs; the service worker fetches fresh files when online, and retains them for offline use. Updates replace downloaded app caches only. Do not clear site data to update the app.

## Scope
Preliminary mobile layout; Korean foundation and tiered speaking practice, not a complete advanced-language course.
