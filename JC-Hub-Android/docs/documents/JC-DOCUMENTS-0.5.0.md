# JC Documents 0.5.0 — Stages 6 & 7
Date: December 23, 2026. Baseline: 0.4.0 plugin / code 6, source SHA-256 30a89239fa0c7993487203c235482ebbdf983fef0ccacf354a773e024a687e1d. Target: com.jc.tools.pdf / code 7 / 0.5.0-plugin. Hub and other modules remain unchanged.

## Stage 6 — Google Workspace (approved picker-only scope)
- New Google Workspace screen: Docs, Sheets, Slides import as actual DOCX/XLSX/PPTX; browse any provider including Drive; choose a local or provider file and save a byte-for-byte copy to a destination selected by the user (25 MB transfer limit).
- Existing editors save copies through the Android document creation picker; if the Drive provider offers a writable location, select it there. Original documents are not modified.
- No OAuth, direct Google account integration, live sync, automatic cloud upload, or added internet permission. The Google Drive Android provider must be installed/available and signed in by the user. Native Google Workspace files/shortcuts require export as actual Office files; native link detection displays explicit guidance rather than attempting to read or launch them.
- Source compile and regression gate: 36 JVM tests passed before Stage 7. Checkpoint is in docs/documents/checkpoints.

## Stage 7 — additional formats
- EPUB: offline, text-oriented reader using container, OPF manifest and reading spine; chapter navigation, contents, adjustable font, last chapter stored per selected file, current chapter TXT export. No script execution, external resources, DRM/decryption, complex layout, external links or images; well-formed XHTML required. Limits: 200 chapters, 2M total text characters, 500K characters per chapter; archives bounded.
- CBZ: supported raster images sorted by numeric filename, page navigation/jump, last page remembered, downsampling for safe display. No CBR/RAR, no comic editing.
- Developer formats: expanded mappings including Dockerfile, Makefile, .gitignore, YAML/TOML/INI, SVG as source, diff/patch, JS variants and additional code types. Existing find, replace, undo, wrap, line navigation, code highlighting and save copy retained. Context-sensitive JSON formatting; XML/SVG well-formedness validation (not schema validation). HTML/SVG source editing only, no execution/rendering remote scripts.
- Binary: paged read-only hex, byte offset jump, save raw copy. Unknown formats are not represented as editable specialized files.
- New dashboard tiles and JC book/cloud vector icons use the existing centered IconButton. EPUB/CBZ open from the internal picker; system Open with registrations remain as in 0.4.0.

## Build & validation
- 41 JVM regression tests passed; actual delivered synthetic EPUB, CBZ, XML, SVG, ZIP opened by rebuilt codecs. Fixture PDF rendered/inspected and its form, selectable text, image-only third page and encrypted sample independently checked.
- Kotlin 2.0.21 compiled app source against Android SDK 36 and actual libraries; SDK D8 recovery build, not full Gradle assemble. Replaced only app-only third DEX and manifest version; reused exact resources and dependency DEX. 14,957 unique final classes; 322 newly rebuilt application classes; 588 baseline APK entries byte-identical. APK integrity, 16 KiB zipalign, version, and v3 certificate checked.
- Original certificate SHA-256: c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0. APK SHA-256: 84da8a921a123a716e065dcbc6be2dc45f481238be6bec1b75f730be68b6443d.
- Original package and signer match prior plugin, version code increases 6 → 7. Install as update, not uninstall. No device/emulator/UI rendering run; Drive provider permissions and write support, rotation/process-death, accessibility, camera, OCR, narrow-screen layout, and existing tools must be checked on real device. Existing in-memory pending save can be lost on Android killing activity; retry save instead of assuming it succeeded.
- Test pack contains 23 synthetic files including its phone checklist; no personal records. Office samples are the existing application templates, not new rich Office designs.
- Source archive includes all baseline project modules, with no signing key; original private key must be restored locally when building. Existing Hub itself is not rebuilt or bundled as new APK, games and other plugins unchanged. No GitHub publication performed.
