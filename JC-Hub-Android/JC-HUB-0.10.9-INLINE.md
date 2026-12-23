# JC Hub 0.10.9 — compact widgets and inline adding

Uses the confirmed Hub 0.10.8 source and approved compact Budget 0.7.28 layout. User confirmed Hub 0.10.7 is installed and authorized using 0.10.8 as the source baseline. Hub is now version code 48; Budget 0.7.29/code 30; Vault 0.7.15/code 5. Original packages and signing key are retained.

## Install

Install Hub, Vault and ONE Budget edition as updates over the existing apps. Budget standalone and plugin use the same package and are alternatives. Do not uninstall. All three updates are needed for inline additions; an older tool displays an update message in the sheet.

No game, Notes, Tasks or Auto Scroll APK is rebuilt or bundled. Installed Shift Yard/Cosmic Freight remains separate. This source does not contain the latest Cosmic Freight game. Optional installer indexes stay empty.

## Widgets

Customize Home > Add widget offers Account quick actions and Password shortcuts. Choose Small, Wide or Compact. Options > Account binds Budget actions and the Quick Tools dock to a card/account; labels include last four digits. Saved layout IDs, themes, order and existing options are preserved. An unpaired Small widget occupies half a row. Tool/game management buttons wrap as whole buttons.

Budget widgets offer Add/Import. Most-used logins has Add password. Explicit viewing/searching can open the appropriate tool; adding passwords, transactions and screenshot imports stays in Hub sheets. Unbound actions ask for an account first. Missing accounts do not silently fall back.

## One saved store per tool

Hub renders the existing Budget transaction/scanner components and submits reviewed requests through Budget's signature-protected provider. Budget validates/commits to its existing database and retains screenshots in its own private files. No separate Hub ledger is created. Drafts are private Hub work in progress; saved screenshot drafts can be reopened inside Hub.

Vault authenticates each Hub addition with its existing master password and encrypts in the Vault process. Hub receives only an acknowledgement. First creation requires explicit matching master confirmation, and can never reset an existing Vault. Password fields are masked, autofill excluded, sheet secured and secret input cleared on background. Hub stores no password drafts. The existing JCV1 file format, KDF, backups and tool biometric unlock are unchanged.

## Add-only

Hub cannot overwrite, edit or delete existing passwords or transactions. Tool providers enforce this. Identical repeated requests do not duplicate records; changed requests reusing an existing ID are rejected. Vault additions use an atomic append operation and stale tool sessions cannot silently erase a Hub addition.

Hub imports do not replace pending transactions, write account balance snapshots or change saved correction rules. Matched existing entries are unselected/read-only here; manage them in Budget. Editing unsaved OCR draft rows before import remains possible. Full edit/delete and account management remain available in the tool apps.

Financial calculations, parsers, forecast separation, duplicate detection, database schema and backup formats are retained. Posted spending is separate from subscription/financing forecasts.

## Build and checks

Use a full JDK 21, Gradle 8.14.3, Android SDK 36 / Build Tools 36.0.0. Set local.properties sdk.dir or ANDROID_HOME.

```
./gradlew :app:assembleDebug :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug :tools:passwords:assembleDebug
./gradlew :core-data:testDebugUnitTest :app:testDebugUnitTest :budget-feature:testDebugUnitTest :passwords-feature:testDebugUnitTest
```

See HUB-INLINE-VALIDATION.json for final results when present. Historical reports in this archive describe earlier releases and are not validation of this update. All new previews/tests use synthetic financial data. Automated Robolectric rendering is not physical-phone testing. Gallery/keyboard behavior, live OCR and biometric hardware need phone testing.
