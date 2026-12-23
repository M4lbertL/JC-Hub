# JC Hub 0.10.10 — Authenticator, PDF and custom finance payments

This continues the previously delivered signed Hub 0.10.9 / Budget 0.7.29 / Vault 0.7.15 baseline. The new Hub is code 49; both Budget editions are code 31 (0.7.30). New Authenticator and PDF plugins are code 1 (0.1.0-plugin). Vault, games and unrelated plugin APKs are not rebuilt or bundled. The original signing keystore and existing package IDs are retained.

## Install
- Update Hub and **one** Budget edition over the existing installation. Do not uninstall.
- In the updated Hub Tools list, choose the Authenticator or PDF APK using Choose APK, then install. Both are optional signed plugins.
- To put them on Home, edit the layout and select them under the shortcuts list (maximum 4, as before). Existing layouts, tool usage and inline add-only Budget/Vault actions are retained.
- Hub version 0.10.10 does not contain new game APKs or modify installed Cosmic Freight. Do not downgrade a device which has an even newer version.

## Financing
Open a financing plan > Show schedule and history > Custom paid amount, or use the custom amount action beside an already-paid installment when editing a financing agreement. Quick ticks still record the scheduled amount.
- For a plan with 4 payments of $100, paying $150 for the first installment makes the schedule $150, $100, $100, $50. Paying $70 instead makes it $70, $100, $100, $130.
- Only the selected installment and the final installment change. Agreement total, regular scheduled amount, dates and other installments stay intact.
- Custom paid amounts are acknowledgments of payments already made, not new transactions. Existing tracker-only and bank-match payment modes remain. Re-link the acknowledgment to an imported bank expense if appropriate; no additional expense is posted.
- A zero final payment is permitted. An amount that makes the final installment negative, conflicts with recorded payments or changes the final payment away from the remaining balance is rejected. Final installment partial payments use Record / match payment.
- Unticking removes the historical acknowledgment and its adjustment, subject to validation of later payment records. Editing a custom history amount is available via the custom action. New backup records contain an optional scheduleAmount field; older backups remain readable. Do not downgrade after creating adjusted schedules.

## JC Authenticator (first release)
- Offline RFC 6238 TOTP codes, SHA-1/SHA-256/SHA-512, six/eight digits, variable period.
- Manual Base32 setup and standard otpauth TOTP QR image import through the system document picker. No proprietary push/passwordless codes or Google migration bundle support.
- Search, favourites, timed codes, sensitive clipboard copy, edit/delete after unlocking.
- Independent master password, 600,000-round PBKDF2-HMAC-SHA256, AES-256-GCM with random nonce, private atomic file, secure screen, lock on background.
- Export the encrypted JCA1 file. Restore is intentionally available only before a new store is created; existing entries cannot be silently replaced. Back up service recovery codes independently. Biometrics, live camera scanning and direct Hub code widgets are not included yet. Do not migrate your only 2FA enrollment until you verify codes and backup recovery on your own device; this first release has not undergone an independent security audit.

## JC PDF (first release)
- Local PDF workspace: open from Android document picker, page navigation, zoom, search selectable text, and open password-protected documents.
- Add text overlays, area highlights, ink/drawn signatures and fill supported AcroForm fields. Marks are flattened into the working PDF content; arbitrary existing text rewriting, OCR for scans, cryptographic signatures and advanced form compatibility are not implemented.
- Rotate/reorder/delete pages, merge PDFs, extract a range, split every page into separate PDFs in a ZIP, convert multiple images to PDF and export the current page as PNG.
- Save separate copies, with optional AES-256 password protection. Original source remains untouched. Protected source exports require a new export password. PDF editing and extraction respect access permissions; protected PDFs cannot be merged as a secondary file in this first release.
- For now documents are limited to 100 MB and 500 pages; images are downsampled for memory safety. Large or unusual PDFs can be slow or render differently. Edits live in the active workspace until saved; save a copy before leaving. The app does not provide crash recovery for an unsaved PDF.
- Uses PDFBox-Android 2.0.27.0 (Apache-2.0) and ZXing core 3.5.3 for QR decoding. No network permission is added to either plugin.

## Build
Full JDK 21, Gradle 8.14.3, Android SDK/platform 36, Build Tools 36.0.0. Set local.properties sdk.dir or ANDROID_HOME.
```
./gradlew :app:assembleDebug :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug :tools:authenticator:assembleDebug :tools:pdf:assembleDebug
./gradlew :core-data:testDebugUnitTest :budget-feature:testDebugUnitTest :app:testDebugUnitTest :passwords-feature:testDebugUnitTest :tools:authenticator:testDebugUnitTest :tools:pdf:testDebugUnitTest
```
Read the new validation report for the actual checks. Earlier release evidence describes the older baseline, not this release. Tests use synthetic information only. Automated tests do not replace live Android device testing.
