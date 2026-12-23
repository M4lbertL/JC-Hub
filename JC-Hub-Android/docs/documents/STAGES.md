# JC Documents phased implementation
Baseline: JC Hub 0.10.10 PDF/Auth 0.1.1 source, PDF package com.jc.tools.pdf code 2. Keep previous private signing key, no Hub or other plugin changes.

## Gates
Each stage is a separate source checkpoint; no subsequent stage begins before source compiles and the stage-specific automated checks pass. Physical Android/Samsung tests are separate.

- [x] 1: dashboard, format routing, compact PDF toolbar, TXT/code/Markdown editor.
- [ ] 2: images, scan/capture, archives, OCR.
- [ ] 3: Office/CSV editors.
- [ ] 4: visual polish, original JC icon system, file-type tiles, compact accessible icon-led toolbars.
- [ ] 5: advanced PDF features, safe redaction, conversions.
- [ ] 6: Google Workspace (requires authorized OAuth client / account).
- [ ] 7: e-books and developer formats.

Use explicit supported features, limitations and tests. Unfinished items must remain unchecked even if a working subset exists. Do not execute opened code, write originals without confirmation, or expose private files to external apps.

### Stage 1 checkpoint
Kotlin compilation succeeded; 6 pure JVM tests passed (routing, encoding, invalid text, bounded input, Markdown escaping, history). No emulator or physical phone rendering was run. Baseline PDF functionality retained; toolbar compacted. No APK yet at this checkpoint.

### Stage 2 working subset
Image editing (raster decode, rotate, flip, pixel crop, brightness/contrast, one-step undo, PNG/JPEG/WebP export) and ZIP viewing, safe per-file saving implemented. Compilation succeeded; nine total JVM tests passed. Image UI not device-tested. Camera scanning/OCR and archive creation UI remain incomplete, so full Stage 2 is unchecked. Stage 3 development is permitted within the initial 1–3 group; no Stage 4–6 work will begin until remaining gates are resolved.

### Stage 3 working subset
CSV/TSV grid (cell edit, add rows/columns); structured editable text runs in DOCX/PPTX and cells in XLSX, formulas read-only, unmodified entries preserved. Compilation succeeded and 15 cumulative tests passed. No claim of Office layout fidelity, formulas recalculation, charts or legacy binary format editing. Stage 3 full scope remains unchecked.

### Initial 1–3 polish checkpoint
Camera capture via Android camera app (not OCR), ZIP creation, multiline field editing, PDF shapes/color/width/size and limited snapshot undo/redo added. Camera Intent chain compile error was corrected; final Kotlin compilation and all 15 cumulative unit tests passed. Full OCR and rich Office visual editing remain pending, so the full 1–3 gate is not closed. No advanced Stage 4–6 completion claim. See JCDocuments-0.2.0-README.md.

Signed APK built and verified using SDK tools. Package com.jc.tools.pdf v3 (0.2.0-plugin), certificate SHA-256 c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0 matches 0.1.1. ZIP integrity and alignment passed. Physical-phone tests and full Robolectric UI rendering remain outstanding.

### Roadmap revision — December 23, 2026
User inserted visual design as new Stage 4; former 4/5/6 renumbered 5/6/7. Use the existing slate/cyan theme, custom distinguishable action and file-type icons, visible essential labels, accessible 48dp touch targets, content-first viewer layouts and no unrelated Hub redesign. Earlier historical notes refer to the old numbering.

### 0.3.0 Stage 2 source gate
Bundled Latin text-recognition API, asynchronous recognition/review, copy/TXT export, image OCR, multi-page capture/import, file-backed scan session, page rotation/reorder/delete, manual four-corner perspective correction and grayscale/contrast filters, image-only multi-page PDF output. Compiled against actual ML Kit API JARs; 18 cumulative pure JVM tests passed including corner geometry. OCR model and Android camera runtime still require device validation. Do not claim full runtime verification.

### 0.3.0 Stage 3 source gate
22 cumulative pure JVM tests passed, including A1 coordinates, styled Word text, new sheet cells and positioned slide text. Added approximate page-style Word rendering, basic run formatting, Excel grid with row/column navigation and blank-cell insertion, approximate slide canvas and new DOCX/XLSX/PPTX templates. Complex layout, charts, formula recalculation, images, slide masters and document pagination fidelity remain limited. Native UI validation remains pending. New Stage 4 visual work can proceed as source polish after this source gate, but no claim that device-level acceptance is complete.

### 0.3.0 Stage 4 visual source gate
Original native vector-line JC icons (JcIcon), color-coded file-type tiles, icon-led dashboard/scan/Office/PDF actions, recent-file icons, and five equally weighted PDF bottom actions with the primary save affordance. PDF filename uses provider display name. Compilation and 22 JVM tests passed; independent DOCX/XLSX/PPTX readers reopened edited real OOXML templates and confirmed content/basic formatting. This is an implementation checkpoint, not a physical-phone screenshot or full native layout acceptance test. Old Stage 4–6 are now Stage 5–7.

### 0.3.0 final Android build gate
Gradle assembleDebug succeeded, including lint vital tasks. Signed non-debuggable plugin verified against original certificate, package version code 4, ZIP and 16 KiB alignment passed. Bundled ML Kit native libraries/models and Office templates present. Full source checkpoint retains other project modules unchanged. Device acceptance still pending; Stages 5–7 not started.

### 0.3.1 Stage 4 alignment follow-up
User phone screenshots showed incorrect compound drawable positions. Shared centered IconButton, consistent padding, five equal PDF actions, matching PDF menus, and five new geometry tests. Stages 5–7 remain pending. See JC-DOCUMENTS-0.3.1.md.

0.3.1 recovery release: 27 JVM tests passed again after reset. App source compiled with actual Android/ML Kit APIs and SDK D8; original signed APK resources/dependency classes retained, DEX validation and APK signature/alignment/ZIP checks passed. Standard Gradle dependency restoration was not completed. Phone acceptance remains pending.

### 0.4.0 Stage 5 implementation
Advanced PDF menu and existing UI retained; fresh raster redaction and compression, TXT extraction, current-page OCR review/export, page image ZIPs, watermark, page numbering, text note management, crop and blank insertion. Source checkpoint; native device testing pending. Stage 6/7 not started.

Stage 5 build gate: 33 JVM tests passed; independent synthetic fresh PDF writer smoke passed. Source-compiled SDK recovery APK signed and verified; dependency DEX/resource identity passed. Full Gradle build and on-device verification not performed. Stage 6/7 remain pending.

### 0.5.0 Stage 6/7 gates
Stage 6 approved scope revised by user: provider picker + import/export, no credentials or direct synchronization. Stage 6 source gate passed 36 tests. Stage 7 source gate passed 41 cumulative tests, plus fixture smoke. EPUB text-only and CBZ raster reader, developer routing, XML validation and binary paging implemented. Both stages have working subsets, and the signed 0.5.0 recovery APK is produced. Full phone acceptance remains unchecked, with explicit limitations in JC-DOCUMENTS-0.5.0.md. See checkpoints for stage-specific test logs and stage 6 code.

### 0.6.0 archive follow-up
User screenshots showed flat ZIP rows and the 1,000-entry limit. Folder browser, file icons, recursive selection, extraction via Android document tree, disk-backed streaming ZIP, RAR4/5/7z/TAR and other archive routing added. 46 tests passed, desktop fixture validation and signed SDK recovery package completed; native Android and phone acceptance pending. See JC-DOCUMENTS-0.6.0.md.
