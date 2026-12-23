# JC Languages — Journey Studio v0.2.0

A desktop-first, static language-learning application. Korean is active; Japanese and Mandarin remain locked. The Korean foundation contains 32 core lessons and 15 speaking lessons (60 scripted prompts), quizzes, handwriting, flashcards, spaced review, dictionary, and locally saved progress.

## Start
Run `python -m http.server 8000` from the repository root and open http://localhost:8000. GitHub Pages requires no build step. In Settings > Pages, choose Deploy from a branch, main, / (root), then save. The site is public; do not commit API keys, personal study backups, or private recordings.

## Release policy
The main branch is the published release. Prepare and test draft changes outside that branch; commit or push a new release only when the owner explicitly requests the commit. Preview updates privately for approval. Never include personal progress in the repository. Use the same repository for future approved releases.

## Speaking
The browser recognition mode compares recognized text, not accent or phonetic accuracy. Record and replay is a self-check. Azure grading requires a separately configured authenticated backend; see integrations/README.md. Azure access tokens are only in memory. The API key must stay on the backend. Actual microphone recognition and live Azure grading have not yet been verified end to end.

## Saves
Study progress belongs to the current browser's origin. Export a progress backup from the private preview and import it into the GitHub Pages site to transfer existing progress. Automatic cross-device synchronization is not implemented.

## Tests
Run `node tests/core.test.cjs` and `node tests/azure.test.mjs`. The Azure test uses mocked provider responses.

## Scope
Preliminary mobile layout; Korean foundation and tiered speaking practice, not a complete advanced-language course.
