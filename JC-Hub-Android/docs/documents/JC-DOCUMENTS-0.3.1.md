# JC Documents 0.3.1 — Stage 4 alignment correction
Baseline: JC Documents 0.3.0 (version code 4), verified saved source and signed APK. User phone screenshots showed compound icons near top/left edges, uneven spacing, and plain PDF menus.

## Changes
- Shared native IconButton draws a coordinated icon/label group, retaining native button click, focus and accessibility. Centered navigation glyphs, centered stacked icons and labels, inline Open icon/text, padded recent-file rows.
- PDF toolbar five equal widths; consistent icon sizing and padding. Image Rotate removes redundant character. Document tool rows use wrap-content minimum heights.
- PDF Edit, Options, Pages and nested lists have dark rounded native menus with aligned icons and readable labels; original indexed actions preserved.
- Same package com.jc.tools.pdf; version code 5, 0.3.1-plugin. Original private signing key required, not included.
- Stage 5 (advanced PDF), stage 6 (Google Workspace), stage 7 (additional formats) remain pending.

## Acceptance on Samsung
Use synthetic files; check normal and increased system font size, dashboard, long filename, PDF navigation and toolbars, menus and image tools. Verify labels do not overlap icons or clip. Device testing required; no physical phone available here.

## Resume
Source changes recovered after usage reset. Build only :tools:pdf:assembleDebug, disable incremental compilation if resuming in a different directory. Keep previous saved files, other plugins and private signing key untouched.

## Build and verification
After reset, restored exactly the saved 0.3.0 APK (SHA-256 746aec21821ac613b0df2993bb585c314629d4e983ae6eae34410c1260ff5d6b) and source (SHA-256 85bca7b7ca35043bf469e50c090a1532b4ee069fbab07526ff09da927d72da7d). Full Kotlin application source was recompiled with Gradle distribution Kotlin compiler 2.0.21 against SDK 36 and actual PDFBox/ML Kit APIs, then compiled to DEX using SDK D8. The recovery packaging route reused the verified 0.3.0 APK's third-party DEX classes/resources and replaced all 242 old JC application classes with 248 rebuilt app classes. DEX validation found 14,883 unique classes and no missing non-platform app type references. The 586 unchanged APK entries include OCR models, native libraries, templates and resources; byte-for-byte comparison passed. Manifest package and signing certificate retained; version raised to 0.3.1/plugin code 5. Original signer SHA-256 c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0. APK ZIP and 16KiB alignment passed. v3 signature verified. SHA-256 24c2fdb1a404651e5404d5199d7a971cd8eb4a156bfdf06833ca611a328ff5e4.

All 27 JVM tests passed, including five new geometry tests. Standard clean Gradle build did not finish downloading dependencies in the reset environment; this is a source-compiled Android SDK recovery build, not a completed Gradle build. Native UI rendering and phone installation remain unverified. Normal builds may still use the project Gradle configuration with Kotlin 2.2.10; recovery helper sources included for audit. No other modules changed.
