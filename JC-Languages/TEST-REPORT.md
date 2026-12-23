# v0.1.0 test report

## Passed
- JavaScript syntax checks for app.js, course.js, sw.js.
- Node VM core suite (mocked DOM): 32 lessons across 5 chapters; 111 unique multi-character course vocabulary items; disabled Japanese and Mandarin tiles; four unique options and exactly one correct answer per quiz item.
- Completion and failure rules, 70% passing threshold; review due date scheduling.
- Local save round trip and invalid backup rejection; speech text mapping; finite coordinates and stroke data.

## Not verified
Actual desktop browser screenshot and acceptance flows: the installed Chromium launcher could not find its browser binary. Therefore actual mouse/stylus input, speech output, downloaded backup, installation/offline behavior and rendered layout still need real browser acceptance testing. Phone design is intentionally preliminary.

## Content review
Beginner course material and writing guides are original draft educational content. A qualified Korean-language review is recommended before a public release. No automatic speech or handwriting scoring; no live synchronization.

## v0.2.0
Core and mock backend tests passed. Real browser preview verified home, 15-lesson navigation, a beginner speaking screen, and graceful unconfigured Azure-mode error. Actual microphone audio and external recognition were not exercised; no Azure account configured. Azure grades verified with mock service responses only.
