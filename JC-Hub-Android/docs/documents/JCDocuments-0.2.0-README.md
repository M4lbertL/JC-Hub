# JC Documents 0.2.0 — first staged update
**Date:** December 23, 2026  
**Baseline:** JC-Hub-0.10.10-PDF-Auth-0.1.1-Source.zip  
**Baseline SHA-256:** daea02f23a65bee2e3ef7209ad95423c0f1e0d8d4c4ba310d334862e3e052f98  
**Baseline Library ID:** libfile_fde3_f-06b194f555ec819198911efd10a525c5_e8df401d62388191bf3a26a4328deaa6

## Product map

```text
JC Hub (existing) / Android Open with
        └─ JC Documents
           ├─ Open / Recent / Create
           ├─ PDF: page viewport, Edit, Undo, Redo, Pages, Save copy
           ├─ Text / code: editable text, find & replace, undo, redo
           ├─ Markdown: source ↔ safe rendered preview → HTML
           ├─ Images: camera / file → rotate, flip, crop, adjust → copy
           ├─ ZIP: browse, preview, save entries / create from files
           ├─ CSV / TSV: cell grid, add rows and columns
           ├─ DOCX / XLSX / PPTX: structured field editing
           └─ Other: bounded read-only hex preview
```

## Compact layout (schematic, not a screenshot)
```text
┌──────────────────────────────────┐
│ ‹  JC Documents            Open │
│ Browse       Create    PDF tools │
│ Camera scan       Create ZIP     │
│ Search recent documents         │
│ PDF        Text/code      Images │
│ Office     Archives       Other  │
│ Recent files                     │
│ (retained file access only)      │
└──────────────────────────────────┘

┌──────────────────────────────────┐
│ ‹  sample.pdf                 ⋮ │
│ ‹        Page 1 of 4 · 100%    › │
│                                  │
│          PDF PAGE VIEW           │
│       Scroll to read / zoom      │
│                                  │
│ Edit  Undo  Redo  Pages Save copy│
└──────────────────────────────────┘
```

## Implemented vs pending

| File type | Viewer/editor provided | Limitations |
|---|---|---|
| PDF | Compact viewer, page jump, zoom, selectable-text search, add text/highlight/draw/sign/underline/line/rectangle, color/width/text size options, forms, merge, split, rotate, move/delete pages, image import/export, password-protected copies | Existing text content cannot be freely rewritten. Marks are not secure redaction. Undo/redo is limited to five unencrypted, small snapshots (8 MB each, 20 MB per stack). Phone rendering not tested. |
| TXT / logs, source code, JSON, XML, YAML and similar text | Native editor, syntax highlight heuristic, line navigation, find/replace, undo/redo, JSON formatting, save copy, text draft recovery | UTF-8 and BOM-marked UTF-16 only; max 2 MB input; highlighting is not an IDE/compiler; code is never executed. |
| MD | Source/preview, simple Markdown rendering, safe HTML export, text editor functions | Partial Markdown grammar; no network fetch, scripts or raw HTML execution. |
| JPEG/PNG/WebP/BMP and supported raster files | Rotate/flip, exact pixel crop, contrast/brightness, one-step undo, export PNG/JPEG/WebP | Max decode target 4096 px; no layers, automatic perspective correction or OCR. Animated formats treated as stills where supported. |
| Camera scan | Full-resolution photo capture through the device camera app using a grant-only temporary URI; opens in image editor | No auto detection, OCR, multi-page camera workflow or physical camera test. Existing PDF tools can convert saved pictures to PDF. |
| ZIP | Read entries, bounded preview and individual save, create ZIP from multiple selected files | Does not execute or automatically extract entries; no RAR, encrypted ZIP or 7z support. |
| CSV/TSV | Paginated cell grid, editable cells, row/column addition, save copy | No formulas/charts; reserializes quoting and line endings; initial Create CSV uses text editor. |
| DOCX/PPTX | Editable existing text runs, select document part, copy export | No WYSIWYG page/slide rendering, image placement, styles toolbar, new slides or rich layouts. Unedited ZIP entries retained; saving invalidates digital signatures if present. |
| XLSX | Structured view/edit existing cells; formulas are read-only, shared strings converted locally when edited | No calculations, charts, full grid formatting or sheet creation; cached formula results are not recalculated. |
| Other | Hex preview | Not a universal editor; legacy Office, EPUB, cloud-native Docs and unsupported binary types are not editable. |

## Stage checkpoints and handoff

| Stage | Result |
|---|---|
| 1 | Source compiled; 6 JVM checks passed. Saved independently. |
| 2 | Source compiled; 9 cumulative JVM checks passed. Image/ZIP subset; saved independently. |
| 3 | Source compiled; 15 cumulative JVM checks passed. CSV and Office structured files; saved independently. |
| 1–3 polish | Camera, ZIP creation, additional PDF edits and bounded undo/redo. Fixed a camera Intent compile error; reran all 15 tests successfully. |
| 4 | Not completed: advanced content-aware PDF edits, genuinely secure redaction, more conversions. |
| 5 | Not completed: Google-native Docs/Sheets/Slides API integration; requires OAuth client and account consent. Android document picker can expose local files/Drive provider files if available. |
| 6 | Not completed: EPUB and additional formats, more developer tools. |

Resume from the full 0.2.0 source, **not** an earlier checkpoint unless explicitly asked to roll back. See STAGES.md. Finish OCR via a verified bundled recognition engine, visual Office layouts and native UI checks before calling 1–3 fully complete. Then proceed to 4–6 with distinct tests and snapshots. Do not add cloud permissions or execute source code without a specific design and user approval.

## Build / installation

Package stays `com.jc.tools.pdf`, version code 3, version name `0.2.0-plugin`. Install over JC PDF 0.1.1; do not uninstall first. It uses the existing private signing key. The external PDF Android chooser entry remains and now says JC Documents. Existing JC Hub may still display its hard-coded PDF name; no Hub APK is rebuilt. Existing document grants/files and other tools are not intentionally modified.

APK built directly with Android SDK 36, Kotlin 2.0.21, D8 and the same PDFBox/Bouncy Castle pinned libraries from the baseline. Build command (restore original private key locally; never put it on public GitHub):
```sh
python3 docs/documents/build-jc-documents.py --sdk /path/to/android-sdk --gradle /path/to/gradle-8.14.3 --deps /path/to/dependencies --out ./build/cli
```
See docs/CLI-BUILD.md for pinned dependency layout. Normal Gradle source is included but Gradle task resolution and Robolectric rendering were not verified here. Android activity execution, camera operation and Samsung-specific layout require on-device testing.

## Safety / preservation
File picker and Save copy use Android's storage access framework. Unknown binary files are read-only; no arbitrary file path access. ZIP contents are bounded and traversal names rejected. Office XML definitions/entities rejected. Capture provider is not exported and grants only a generated temporary image URI. Original files are not automatically overwritten. All tests use synthetic fixture content; no personal statement data or financial screenshot was used.
