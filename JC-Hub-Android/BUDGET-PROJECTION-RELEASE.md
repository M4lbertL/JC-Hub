# JCBudget 0.7.27 — One Income & expenses view

Continues the saved 0.7.26 compact workspace in place. Budget plugin and standalone advance to version code 28. Hub remains the existing 0.10.8 baseline; its app source and Vault source are unchanged, and no Hub/Vault/game APK is delivered for this Budget update.

## One card and one date range

Spending Outlook and the separate Income & expenses chart are merged into one Income & expenses section. It contains Actual / Projected, one timeframe selector, the chart, recorded-category disclosure, transaction review and the coming-payment list. Orbit Flow and Slate use this same section. The duplicate chart and Slate's duplicate Overview month selector are removed. The floating Add button and compact filters remain.

Projected is the initial view. Actual shows posted income/interest and posted expenses less refunds through today. Non-historical tracker-only financing payments count as recorded spending on their payment date; history-only paid ticks do not invent expenses. Other existing bank/account balances and monthly-leeway calculations remain unchanged.

Projected adds pending and future-dated income, interest, expenses and refunds, uncovered financing installments and active subscription charges. Regular charges and annual fees are included separately. Paused/cancelled subscriptions and zero-amount trial reminders are excluded. Upcoming entries, chart and totals use the same displayed dates and currency. The monthly arrows now move this single range, including January 2027 and later months. Today, week, next week, month, next month, rolling periods and custom dates remain available. Choosing a period updates the month used by the monthly Overview cards. Undated expected income is described below.

Past dates do not acquire new subscription forecasts. Unpaid financing due earlier in the currently selected period remains a forecast obligation when that period extends through today or into the future; old historical periods show recorded activity. The projection is an estimate, not an account balance. It never posts transactions or withdraws money. Bills and card-statement repayments are available in the calendar but excluded from this spending projection to avoid presenting card purchases and their repayments as two expenses.

## Payments and duplicate forecasts

Known financing matches count once. An expense linked in financing payment history covers the matching portion of its installment. A linked pending/future expense is counted on the transaction's date and its same portion is removed from the installment forecast. Tracker-only payments follow the same principle. Already-paid history ticks reduce the installment without adding a second bank expense. Missing ledger links no longer cover a forecast; their payment history is retained for review. Imported financed purchases are not silently treated as repayment of the debt.

A new optional Subscription forecast selector in manual entry and screenshot row review explicitly matches an expense to a nearby subscription charge in the same currency and compatible payment account. None / Separate purchase keeps them independent. Partial matches reduce only the covered amount. When regular and annual charges fall on the same date, regular + annual fee can match a combined bank charge; amounts cover the regular portion first, then the annual remainder. A match does not create a new expense or mark an unrelated transaction paid. Calendar subscription entries use confirmed posted matches: fully covered charges show Paid, partial charges show their remainder, and pending matches remain forecasts rather than paid.

Review possible matches appears when a similarly named expense has the same amount near a subscription due date. Suggestions are not silently treated as payments. Use existing entry confirms the relationship; the actual amount, date and transaction ID are kept. Until reviewed, an unmatched scheduled charge remains an additional forecast and can overlap a recorded or planned purchase. The user can keep it independent if it is a different purchase. Undo a match by editing the expense and selecting Separate purchase / no match. This changes the forecast relationship, not the transaction amount. Existing financing matching/payment-history controls are retained.

The optional transaction forecast field is included in JSON/encrypted backups and scan/manual drafts. Older data defaults to an empty match without changing balances or saved records. Replacing a matched pending import with a posted screenshot/CSV row retains the match; undoing that import restores the original pending record. CSV is not a complete settings/relationship backup; use JSON/encrypted backup to retain all relationships. Stale matches are retained as metadata and can be cleared or changed when a subscription's schedule changes.

## Expected income

Dated pending or future income appears in its entered period. An existing Monthly leeway income target is a total expected monthly amount, not extra income on top of receipts. For a complete calendar month, the projected income adds only the target still uncovered by recorded and dated planned income in that month. If known income already exceeds the target, no negative correction is made. No undated monthly target is spread across daily or weekly views and no payday or future salary is guessed. Use a dated pending income entry for a specific day/week. The Breakdown shows dated and undated expected income separately. Use Plan income in Monthly leeway to set a monthly target.

## Compatibility and delivery

Original package com.jc.tools.budget and signing/preview-debug.keystore are retained. Both editions share the package and code 28; choose plugin or standalone as the update for the installed Budget app. Standalone retains its launcher and does not require JC Hub authorization. No uninstall/reset is part of the update. The bank parsers, decimal formatting, direct balances, statements, exact final-payment calculation, financing frequencies, subscriptions, saved layouts, privacy and unrelated plugins remain in the existing workspace.

Source package includes the unchanged Hub/Vault baseline so the workspace remains complete. Missing Hub 0.11 changes have not been reconstructed. No phone saves are included. This release does not replace the user's installed Hub, Vault, games or other tools.

## Build and validation

Use JDK 21, Gradle 8.14.3, Android SDK 36 and Build Tools 36.0.0. Build :tools:budget:assembleDebug and :tools:budget-standalone:assembleDebug. Run :core-data:testDebugUnitTest :budget-feature:testDebugUnitTest :app:testDebugUnitTest :passwords-feature:testDebugUnitTest. BUDGET-PROJECTION-VALIDATION.json records actual checks; evidence/projection-current holds the successful build log and test XML, and evidence/screenshots contains synthetic renders.

Checks include future January totals, actual/projected switching, one chart in both layouts, month navigation, weekly/daily dated income, full-month income targets, exact final installments, regular/annual subscription fees, partial and combined-charge matches, pending replacements/undo, old JSON, encrypted backups, drafts, currencies, refunds and preserved transaction amounts. Existing integration/import/deletion/scanner/layout tests remain. No physical-phone installation, live Hub integration or biometric hardware test is claimed.

Validation complete: all 324 automated tests passed (136 data, 94 Budget UI/feature, 61 Hub integration, 33 Vault), with zero failures/errors/skips. Both Budget APKs compiled and passed certificate, package/version, launcher/permission, ZIP CRC and 16KB alignment checks. Physical-phone runtime remains untested.
