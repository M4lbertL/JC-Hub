# JC Hub 0.10.8 Compact / Budget 0.7.26

Continues the uploaded JC Hub 0.10.7 Orbit Flow source and its matching Budget 0.7.25 plugin. Both uploaded APK hashes match the baseline validation record. This is an incremental presentation update, not a reconstruction of missing Hub 0.11 changes.

## Smaller default screens

- Hub Home drops the oversized greeting and duplicate dashboard subtitle. Weekly/monthly spending uses small calendar-progress rings beside amounts. Upcoming payments become three compact rows rather than a horizontal set of tall cards. The displayed forecast total still covers every applicable payment, not only the three previews. Tap to open the full calendar.
- Quick Tools is a compact action strip; Small and Compact widget sizes remain supported. Vault Home shortcuts use short title-only rows, with the existing unlock routes. Existing layouts, widget sizes, order and preferences are preserved. Widget customization keeps drag/reorder and size controls visible; position/account/hide-amount settings sit under Options.
- Budget Overview uses one timeframe menu rather than four quick selectors plus a duplicate menu. Currency remains beside it. Spent and income share one row. Category breakdown and detailed forecast explanations expand on demand. The first three pending/future entries and agreement payments are shown; More retains access to all entries. Manual/screenshot/CSV transactions, refunds, splits, dates and forecast calculations are unchanged.
- Budget's compact account summary removes the decorative large image and separate full-row orbit button. The larger account orbit remains available via Orbit. The Transactions banner is replaced by a simple heading. Calendar filters use compact selections without repeated field labels.
- Financing payments keeps the timeframe visible. Currency, provider and paid-status controls sit behind Filters, with the active values always shown. Non-default filters reopen visibly when returning from a payment. The progress ring and repeated instructions are removed; remaining/scheduled/paid totals remain. Payment rows retain date, plan, provider, installment, status, amount and partial-payment detail. Tap to use existing record/match/edit flows.
- Controls retain normal tap targets; this does not globally shrink text or change display scaling. The floating Add button, Arctic Night/Slate themes, all financing frequencies and exact final payments remain.

## Preserved behavior

Financial model/calculations, bank parsers, duplicate detection, import drafts, statements, account grouping, original signing key, saved layout persistence, Hub shortcut routes and Vault privacy/encryption code are unchanged. Forecasts remain separate from posted spending. No ledger entries, subscriptions, financing plans or layouts are deleted or reset. All Vault source and shared data modules are retained unchanged; Vault APK is not rebuilt. No games or unrelated plugins are bundled or replaced by the Hub APK.

## Installation and baseline

Hub: com.jc.hub.preview, version 0.10.8-compact, code 47. Budget: com.jc.tools.budget, version 0.7.26 / 0.7.26-plugin, code 27. The Budget editions are alternatives for the same installed app. Use the edition you need as an update; keep app data in place. Standalone remains accessible without JC Hub authorization. The original certificate is checked against both uploaded APKs.

The supplied source is Hub 0.10.7, not the 0.11 installation previously reported on the phone. Do not uninstall or force a downgrade of a newer Hub. If Android rejects this build as older, retain the installed Hub and use its matching source to merge this UI pass. The Budget update can be used independently. No physical phone installation, live Hub session or biometric hardware is claimed as tested.

## Build and checks

Use JDK 21, Android SDK 36, Build Tools 36.0.0 and Gradle 8.14.3. Configure local.properties or ANDROID_HOME. Build Hub and both Budget editions, then run core-data, app, budget-feature and passwords-feature unit tests. COMPACT-VALIDATION.json records actual counts, APK hashes, package/certificate/alignment checks and preserved baseline files. The evidence/compact-current directory contains test reports and successful build log; synthetic phone-width renders are under evidence/screenshots.

UI tests were adapted to select the single timeframe menu, reveal optional filters, wait for stable account overview semantics, and scroll a widget into view before adding it. New tests check compact heights at 360dp, hidden/retained filters, period/custom-date controls, category disclosure, forecast totals beyond the shortened preview and the existing Vault/Quick Tools routes.

Validation complete: 292 tests passed across the four modules, zero failures/errors/skips. Hub and both Budget APKs compiled and passed original-certificate, package/version, 16KB alignment and ZIP CRC checks. These are automated tests and rendered screens; physical-phone runtime remains untested.
