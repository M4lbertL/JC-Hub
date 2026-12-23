# JC Hub · Android
Development workspace for the JC tool suite and game catalog.

Project credit: **Michael Lomugdang**.

**Snapshot:** 2026-12-23 · Hub 0.10.10 · Budget 0.7.30 · Vault 0.7.15 · Authenticator 0.1.1 · Documents 0.6.0

![Historical synthetic Hub dashboard preview](docs/github/hub-dashboard.png)

## Where to start

- [Continuation instructions](AGENTS.md) — scope, data, signing and release rules.
- [GitHub setup and workflow](docs/github/WORKFLOW.md) — initial upload and future updates.
- [APK catalog and hashes](docs/github/release-manifest.json) — records 16 signed APKs; binaries are not in the source branch.
- [Documents current handoff](START_HERE-JC-DOCUMENTS.md) and [0.6.0 report](docs/documents/JC-DOCUMENTS-0.6.0.md).
- [Original project handoff](START_HERE.md) — historical context; version references may be older.

## Apps and tools

**JC Hub** brings the tools and games together and provides quick actions for adding transactions and passwords.

| App or tool | What it does |
| --- | --- |
| Budget | Track transactions and review accounts and financing. |
| Vault | Keep and manage passwords. |
| Authenticator | Set up authentication with QR scanning and biometric unlock. |
| Documents | Browse, search, select and extract files and archives. |
| Notes | Keep notes. |
| Tasks | Keep track of tasks. |
| Auto Scroll | Automatically scroll content. |
| Games | Browse the game catalog. |



Budget has a Hub plugin and a standalone edition. Choose one Budget edition.

## Modules and releases

| Project | Version | Source |
|---|---|---|
| Hub | 0.10.10 | `app/` |
| Budget plugin / standalone | 0.7.30 | `tools/budget/`, `tools/budget-standalone/`, `budget-feature/` |
| Vault / passwords | 0.7.15 | `tools/passwords/`, `passwords-feature/` |
| Authenticator | 0.1.1 | `tools/authenticator/` |
| Documents | 0.6.0 | `tools/pdf/` (legacy module/package retained for update compatibility) |
| Notes / Tasks / Auto Scroll | 0.7.14 / 0.7.13 / 0.7.13 | Recovered APKs only; latest independent source not present |
| Games | Game catalog | Latest game projects not present in this source snapshot |

Shared code: `core-data/`, `core-model/`, `core-ui/`.

![Historical compact Budget preview](docs/github/budget-compact.png)

### Current changes

- **Documents 0.6.0:** folder-based archive explorer, file icons, breadcrumbs, sorting/search, file selection and folder extraction; ZIP/RAR/7z and supported additional libarchive formats. See release report for limitations (including encrypted and multi-volume archives) and pending Android phone testing.
- **Authenticator 0.1.1:** selected switchable list/grid layout, biometric unlock and QR camera setup. Read [Authenticator release notes](docs/JC-PDF-AUTH-0.1.1.md) before changing enrollment or recovery.
- **Budget 0.7.30:** compact overview, account screenshot review and custom financing payment affecting the final installment. Hub inline password/transaction additions are append-only.


## Build and install
Open this repository root in Android Studio (Android SDK 36, Java 17). See original Gradle configuration and current module handoffs. Restore the original signing key privately at `signing/preview-debug.keystore` before building compatible updates. Never upload that key to GitHub. Documents 0.6.0 was produced with the documented SDK recovery build, not a clean Gradle assemble; phone acceptance remains pending.

Public snapshot: signing keys and hard-coded passwords are omitted. Gradle uses local debug signing by default. For compatible updates or the standalone build scripts, configure the appropriate private key and credentials locally; never commit them. Validation logs have truststore passwords redacted.

Choose only one Budget edition. Never downgrade an installed APK. Releases are archived independently, not bundled into a rebuilt Hub. This snapshot packaging did not change application source or rebuild any APK.

## Repository layout
```
app/                  Hub
tools/                individually buildable tool targets
budget-feature/       Budget feature
passwords-feature/    Vault feature
core-*/               shared modules
docs/                 release history, tests and recovery
artwork/              original design/assets
AGENTS.md             future agent handoff
signing/README.md     key kept separately
```
