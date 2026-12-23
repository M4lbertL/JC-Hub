# JC Documents 0.4.0 — Stage 5 Advanced PDF

Baseline: verified 0.3.1 source SHA-256 594480cf5f6d0e1962bcb7d3df93126bc8fb4bb7a976aee4e3ac1ace7c4faaed; APK SHA-256 24c2fdb1a404651e5404d5199d7a971cd8eb4a156bfdf06833ca611a328ff5e4. Only tools/pdf and this documentation changed. Package com.jc.tools.pdf; version code 6.

## PDF edit
- Existing compact icons and toolbar retained.
- Draw, add text, highlight, forms, password protection, underline, rectangles, undo/redo retained.
- Watermark current/all upright pages; page numbering; add/manage PDF text notes; insert a blank page and crop visible area. Crop hides content and is not redaction. Existing text cannot be arbitrarily rewritten in-place; basic stamps use Helvetica-compatible characters; existing PDF signatures may invalidate after editing.
- Redaction workflow: draw normalized rectangles; preview black regions; mark multiple pages; save redacted copy. Page restructuring, undo, other conversions and OCR blocked while marks pending. Fresh image-only PDF contains masked page pixels, not original PDF objects, streams, metadata, attachments, forms or text. Source remains unchanged; marks stay in working session after export until cleared. Verify the exported copy and all selected areas before sharing. Export up to 150 pages / 100 MB; raster resolution capped at 2400 pixels on longest side.

## Convert/export
- Extract current/all selectable text to TXT; render current page OCR with bundled ML Kit, review/copy/export TXT; export all pages as PNG or JPEG ZIP.
- Image-only compressed copy with quality 55/75/90; not guaranteed smaller, loses editable text, links and forms. New PDFs can be password-protected; protected sources require password for raster PDF outputs and new plain-text/image conversions are disallowed. No cloud upload or network permission added.
- Large conversions run in background with modal progress and bounded output. User picks the export location, original file is not overwritten.

## Stage gates
Stage 6 (Google Workspace) and Stage 7 (additional formats) are not started. Device acceptance is still required: synthetic rotated pages, OCR, note appearance, password export/reopen, page crop, redaction selection and output at portrait/landscape, verify no original content recoverable. Do not test with personal statements until validated on device.

## Final build validation
- 33 pure JVM tests pass, including six new normalized-mask and bounded PDF writer tests.
- Independent desktop PDFBox smoke test ran against the actual FreshRasterPdf writer and a synthetic two-page portrait/landscape raster: reopen, zero extracted text, no annotations/forms/metadata/names, black masked sample and green unmasked sample, original synthetic secret string not present. This does not exercise Android Bitmap/PDFRenderer or real touch selection.
- Source compiled against actual Android SDK 36/PDFBox/ML Kit API jars using Kotlin 2.0.21 and SDK D8. Reused the baseline 0.3.1 dependency DEX and resources byte-for-byte; replaced app-only third DEX. 14,918 unique final classes, 283 rebuilt JC classes, no unresolved non-platform app type references. 588 baseline entries byte-identical, including native OCR, templates, and dependency DEX. No full clean Gradle build executed in this temporary environment.
- APK verified ZIP integrity, 16 KiB alignment, v3 signature, package com.jc.tools.pdf version code 6 / 0.4.0-plugin. Original signer C005CAAD35587708AB9F4EE0F93D0D30F56044E42C5CB30E1BAF5D423B76CCD0. APK SHA-256 f3d1ae45ce63030b9c5641cc7bcf43da1ec41214f7422470483823b3e7c1274b.
- Physical Android/Samsung rendering, device capture/OCR, annotation icon appearance, redaction touch mapping and protected export reopening remain pending. Redaction is only safe if the user marks all sensitive regions and checks the actual exported file. Existing originals and other backups are not sanitized. No other apps rebuilt or bundled with the new APK.
