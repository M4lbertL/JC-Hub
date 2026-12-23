# JC PDF / Authenticator 0.1.1 continuation

Read [updated release guide](docs/JC-PDF-AUTH-0.1.1.md) first. Only the two tools have changed. Restore the original signing key from the prior private source archive. Previous sections below are historical.

---

# JC Hub 0.10.10 — Authenticator, PDF and financing

Read JC-HUB-0.10.10-TOOLS.md and JC-HUB-0.10.10-VALIDATION.json first. Previous release notes below are historical.

---

# JC Hub inline update — 0.10.9

Read JC-HUB-0.10.9-INLINE.md first. This is the authorized Hub/Budget/Vault continuation. Older notes below are historical. Read HUB-INLINE-VALIDATION.json for actual final validation when present.

---

# Budget-only continuation — 0.7.28

Read BUDGET-0.7.28.md and BUDGET-COMPACT-VALIDATION.json for this update. The confirmed baseline is JCBudget 0.7.27. Only Budget standalone/plugin APKs are produced; Hub/Vault/game source and apps are not updated. The historical Orbit Flow notes below describe the recovered base workspace, not this release.

---

# JC Hub 0.10.7 — Orbit Flow

This continues the verified 0.10.5 Hub recovery source, with Budget 0.7.25 and Vault 0.7.14. The missing 0.11/0.12.3 Hub source has not been reconstructed. Hub code is 46, Budget code 26, Vault code 4. Keep the original signing/preview-debug.keystore.

## What is new

Quick Tools on Home opens Budget expense/income entry, scanner, payment calendar, subscriptions and financing; Vault search, new login and generator shortcuts use the normal unlock flow. Budget now accepts the matching entry routes. Vault entry links open the selected login after unlock, with the password masked and the existing reveal/edit/delete authentication intact.

Customize Home offers Weekly expenses, Monthly expenses, Subscriptions & financing and Most used logins. To add all four, choose the Orbit Flow layout preset from the layouts panel. Existing layouts are preserved. Orbit Flow follows the selected Orbit Dock concept: calendar-progress spending arcs, a horizontal payment ribbon, a circular action dock, and title-only Vault tiles. The arcs indicate elapsed days in the week/month, not a budget limit. Every widget, including Quick Tools, can be dragged, moved using Top / Middle / Bottom buttons, resized to Small/Wide/Compact, and saved in named layouts. Home data refreshes when returning to Hub and every minute while Home is visible.

Weekly dates run Monday–Sunday. Monthly dates follow the calendar month. Both cards count posted expenses less refunds through today, in the selected currency/account. Pending/future purchases, transfers and card repayments are excluded. Existing split-category transactions are counted once by their full transaction amount. Hide amounts is available per card.

Subscriptions & financing shows the next 30 days inclusive of today. Paid financing installments and zero-amount trial reminders are excluded; partial installments show only the remaining amount. Subscription forecasts include active scheduled charges and applicable annual fees. Its currency can be chosen using an account in Customize Home; its schedule always covers all accounts in that currency. These forecasts are separate from recorded spending and must not be added to it as another expense total.

Most used logins ranks entries by opening their details, with favourites/title order as the initial fallback. Unlock Vault once to refresh the initial list. Hub receives only up to four entry IDs and display titles. No usernames, passwords, websites, notes, encrypted vault files or encryption keys are exported to Hub. Titles are cached privately in the Vault app so shortcuts remain visible while Vault is locked. Turn off Show login titles in JC Hub in unlocked Vault settings to remove the cache. Vault's encrypted file format, KDF and encryption are unchanged. Existing encrypted backups and master passwords remain in use.

## Installation

This Hub APK contains NO bundled plugin APKs. It cannot replace Shift Yard, Cosmic Freight or other installed games with an older bundled build. Game source and installers are excluded from this update package; no games, Notes or other unrelated plugins are rebuilt for this release. Older game source remains in the prior saved archives and must not replace newer game projects. Choose APK in Tools/Games is an explicit manual installer for a file you select.

Install Hub, Budget and Vault as updates, without uninstalling them. Budget plugin and standalone share com.jc.tools.budget and code 26: choose one edition. Vault retains com.jc.tools.passwords. Other installed apps and their private data remain separate.

If Android reports that your Hub is newer than code 46, keep that installation. Do not uninstall it or force a downgrade. Recover the newer Hub source and merge these changes instead. The source package does not contain phone saves.

## Build

Use JDK 17/21, SDK 36 and Build Tools 36.0.0. Configure local.properties for your SDK or set ANDROID_HOME.

```powershell
.\gradlew.bat :app:assembleDebug :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug :tools:passwords:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :budget-feature:testDebugUnitTest :passwords-feature:testDebugUnitTest
```

Do not run the historical installer-bundling scripts for this release. Deliver the three tools separately; leave app/src/main/assets/optional/index.json and sha256.json empty and exclude all plugin APKs from app assets.

Read QUICKTOOLS-VALIDATION.json for the actual validation of this release. RECOVERY-VALIDATION.json and old release notes describe the prior recovery build. Phone installation and live biometric hardware remain untested unless explicitly recorded in the new report.
