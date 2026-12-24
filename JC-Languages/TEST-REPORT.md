# Dark appearance and reload persistence test report

## v0.2.3: Settings navigation from a cached page

Reproduced the reported failure with the actual original HTML and current app.js: clicking Settings changes the hash and breadcrumb but leaves Home visible because `window.JCVoices.markup` is missing. The old HTML never requested the new helper scripts. Added `tests/navigation.test.cjs`, which failed with that exact exception before the fix and passes afterward.

The published app.js now includes theme, voice setup, core app code, and update handling, with idempotent helper initialization. It works when an older HTML shell requests app.js alone. Source is maintained in app-core.js and the helper files; scripts/build-app.cjs creates the static entry point and supports --check. The UI version label is synchronized from app code, and published assets/cache/recovery links advance to v0.2.3. No save schema, storage key, or progress-writing logic changed.

Passed: sidebar and avatar Settings clicks with original HTML, repeated switching, direct #settings entry, reload, browser back/forward, theme persistence, exact saved-progress preservation, both upgrade recovery paths, offline reload, existing core and Azure suites, all 38 browser accessibility audits, generated-bundle consistency, JavaScript syntax, and git diff --check. Tests use temporary browser profiles and synthetic saves.

## v0.2.2: cached-app upgrades and Korean voice setup

Passed the existing core, mocked Azure, and browser suites again, including 38 WCAG A/AA screen audits with the new voice setup in both themes. Added `tests/upgrade.test.cjs`: loads the actual original v0.2.0 app, then simulates stale unversioned HTTP/edge responses after deployment. Verified two recovery paths (service-worker update and versioned recovery link), the v0.2.2 theme dropdown, offline reload, exact learning-save bytes, and unrelated localStorage/cache preservation. Voice tests cover absent voices, a mocked Korean voice becoming ready through `voiceschanged`, manual recheck, and the missing-audio shortcut to installation help. The Windows settings link and instructions are checked; no OS installer, microphone, or generated audio was run.

Changes: versioned HTML asset references; cache-bypassing service-worker installation and online fetches; scoped offline lookup; update lifecycle handling; visible v0.2.2 label; `voice-setup.js`; missing-audio help routing; setup button styling; README recovery and voice instructions. Local storage keys and save schema remain unchanged. The tests model stale caches; they do not inspect the user's Opera profile or establish which cache layer served their screenshot.

Tested December 23, 2026 against a separate sparse clone of M4lbertL/JC-Hub, base `49ca409f4a38ff271ece841c81f8157deaf2ec94`, on local branch `codex/languages-dark-theme`. Validation and local preview preceded the owner's explicit approval to commit, push, and deploy this release.

## Changed files (relative to JC-Languages)

| File | Change |
| --- | --- |
| `theme.js` (new) | Dark/Light/System preference, early application, device and cross-tab updates, separate storage key, graceful storage failure. |
| `styles.css` | Semantic light/dark colors across all screens, controls, feedback, speech, charts, decorative sidebar, and handwriting canvas; readable muted text and keyboard focus. |
| `index.html` | Dark fallback and theme initialization before stylesheet. |
| `app.js` | Settings selector and storage warning; theme-aware canvas redraw; accessible progress indicator names. |
| `sw.js` | New cache version and theme script included in the offline shell. |
| `tests/browser.test.cjs` (new) | Real Chrome reload, learning flows, compatibility, accessibility, and offline regression tests. |
| `README.md` | Theme behavior, save boundaries, and repeatable browser test instructions. |
| `TEST-REPORT.md` | This report replaces the outdated browser-testing status. |

## Passed

- `node tests/core.test.cjs`: all existing course, quiz, completion, review scheduling, storage, handwriting data, speech matching, and WAV encoding checks.
- `node tests/azure.test.mjs`: existing authenticated endpoint and mocked provider checks.
- `node tests/browser.test.cjs`: installed headless Chrome, Playwright 1.66.1, axe 4.14.1; temporary test profile and localhost server.
- 38 automated WCAG A/AA screen audits with no violations: eight main screens in both themes, lesson study/quiz/answer feedback, speech prompt/recognition feedback/mocked Azure feedback/engine settings, plus all eight main screens at a 390px mobile viewport.
- Theme choice persists across actual page reloads; Dark defaults even on a light device; System follows live device changes; explicit Light overrides a dark device; theme changes sync across tabs.
- A representative original schema-1 save restores exactly: lesson score/time, review due date/interval/count, writing repetitions, speaking attempts and pass state, XP, days, romanization preference, last lesson ID. Startup and all theme changes preserve its stored bytes.
- A lesson completed through real quiz buttons, a flashcard review rating, and pointer-drawn handwriting practice persist after reload and opening a new tab. A speaking self-check completion recorded through the existing persistence function also survives. Existing completion scores, writing counts, and speech attempts remain intact.
- Exported backup equals in-memory progress. Importing a legacy backup restores it; reload retains it and preserves the independently chosen theme.
- Offline reload retains theme and learning progress with the service worker controlling the page.
- When local storage throws, the app still renders and changing the theme shows an honest unsaved-preference warning.
- No horizontal overflow on the eight main mobile screens; visible keyboard focus; no browser JavaScript exceptions. Desktop and mobile screenshots inspected.
- `git diff --check`: clean. JavaScript syntax checks: clean.

## Save finding and boundaries

No defect was found in existing completed-progress persistence, so its key, schema, normalizer, and write logic were preserved. The added theme never rewrites that save. All data in tests was synthetic; no production browser profile or personal progress was accessed, cleared, or imported.

Unfinished quiz answers, the current question, and unrecorded strokes remain session-only as before. Saved progress is local to the same browser origin; this does not add account or cross-device synchronization. Storage must be enabled for persistence.

Automated accessibility audits are not a full manual assistive-technology certification. Microphone recognition, speech playback, live Azure service, and PWA installation were not exercised; Azure feedback rendering and provider behavior were tested using fixtures/mocks. This change does not alter those integrations.
