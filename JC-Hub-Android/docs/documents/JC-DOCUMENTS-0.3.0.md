# JC Documents 0.3.0 — scan, Office and visual controls

Baseline: verified JC Documents 0.2.0 source, SHA-256 3de8000ba76ddc4961d2717b306ec15a50314e840e6fc3ef999aa9ea80b8c4e8. Package com.jc.tools.pdf, version code 4. Original signing key retained privately.

## Stage 2
- Camera or multiple imported photos, up to 20 pages per scan.
- Private file-backed session, capture through Android camera, perspective correction with draggable corners, rotation, grayscale/high-contrast filter, reorder/delete pages and export image-only multi-page PDF.
- Bundled ML Kit Latin recognition API, per-page and image-editor recognition, review/correct text, copy or TXT export. No explicit app internet permission; no cloud OCR endpoint.
- Existing image/ZIP tools preserved.
- Recognition quality, actual camera and PDF output rendering must still be confirmed on a device. OCR is not a searchable PDF layer; manual corners are not automatic edge detection.

## Stage 3
- Word: approximate paper-style paragraphs, alignment, existing text-run editing and basic bold/italic/underline/size/color formatting; 50-paragraph sections.
- Excel: real A1-addressed grid, paginated rows/columns, jump to cell, edit existing and new cells; original formula values read-only, not recalculated.
- PowerPoint: approximate positioned text-box slide preview and basic run styling, plus accessible text fields.
- Create genuine DOCX, XLSX and PPTX from bundled minimal templates; CSV/TSV creation and grid support.
- Complex layouts, images, charts, table geometry, masters, actual pagination and full fidelity are not complete. Originals remain separate, and unedited package entries retained. Digital signatures are invalidated by edits.

## Stage 4 — visual design (new stage)
Original native JcIcon set, differentiated file-type colors and tiles, icon-plus-label action rows, accessible navigation, compact PDF bottom bar and provider filenames. No unrelated JC Hub redesign.

```
Dashboard                    Document / PDF
┌──────────────────────┐    ┌──────────────────────┐
│ ‹ JC Documents  Open│    │ ‹ Filename         ⋮ │
│ New   Scan  PDF  ZIP │    │ ‹    Page 1 / 4    › │
│ Search recent        │    │                      │
│ PDF   Word   Excel   │    │      PAGE VIEW       │
│ Slides Code  Images  │    │                      │
│ Archive      Other   │    │ Edit Undo Redo Pages│
│ Recent files         │    │            Save      │
└──────────────────────┘    └──────────────────────┘
```
Schematic layout only, not captured from a phone.

## Gates / resume
1 Core documents (previous).
2 Source compiled, 18 cumulative unit tests; OCR and scanning physical runtime pending.
3 Source compiled, 22 cumulative unit tests; independent real Office file reopen checks passed.
4 Source compiled, 22 cumulative unit tests; icon/layout implementation, actual narrow-screen device visual check pending.
5 Advanced PDF editing, secure redaction, conversion.
6 Google Workspace (OAuth approval/client needed).
7 Further formats and advanced developer tools.

Resume from the newest full source, not older checkpoints. Keep the previous project and signing key; no other apps are rebuilt. Build normally with Android Studio or Gradle `./gradlew :tools:pdf:assembleDebug` with SDK 36, original signing key and Maven dependencies. The old 0.2.0 direct SDK script does not package ML Kit and is obsolete for 0.3.0. Use Gradle (or the separately documented new SDK build if provided).

## Samsung phone acceptance checklist
Use synthetic files rather than confidential data.
1. Install in-place over JC Documents 0.2.0, do not uninstall. Open from JC Hub and separately from Android Open with. Verify the file title and all tool icons at normal and increased system font size.
2. Scan two pages, correct corners, rotate one, reorder and export PDF; verify page count/order and open original photos separately. Cancel/reopen the camera and rotate the phone during capture to check recovery.
3. Recognize a printed test paragraph; verify recognition with Wi-Fi/mobile data disabled, edit resulting text and export TXT. Try a blank page and a blurry page.
4. Open and edit a synthetic Word, XLSX and PowerPoint document, save copies, and reopen in other viewers. Confirm formulas remain untouched and source files unchanged. Check document navigation on a narrow screen.
5. Open PDF, edit, undo/redo, page navigation, save a separate copy and verify no tool overlaps the page.
6. Verify other Hub plugins and games were not touched.

No emulator or physical phone access was available for this build. Source tests and package verification do not certify on-device UI or OCR operation.

## Final APK verification
- Gradle 8.14.3 / AGP 8.13.0 / Kotlin 2.2.10: assembleDebug BUILD SUCCESSFUL, including lint vital tasks. Manifest is non-debuggable.
- APK: JCDocuments-0.3.0-Plugin.apk; com.jc.tools.pdf, version code 4, version 0.3.0-plugin; Android API 28–36 target SDK 36.
- Original signer SHA-256: c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0; APK v2 signature verified.
- ZIP integrity and 16 KiB APK alignment passed. Bundled OCR models and ARM64 native library, genuine Office templates, public PDF VIEW handler and protected Hub entry confirmed present. No INTERNET or ACCESS_NETWORK_STATE manifest permission.
- APK SHA-256: 746aec21821ac613b0df2993bb585c314629d4e983ae6eae34410c1260ff5d6b.
- Existing Hub app, its bundled older APKs, and all other modules remain unchanged. Install this updated Documents APK separately; no uninstall warranted for the verified baseline. Do not publish the private original signing key.
- Device testing and full Office fidelity remain pending. No other stage has been implemented.
