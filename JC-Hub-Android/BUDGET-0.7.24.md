Original Budget 0.7.24 release notes. Its historical evidence is under evidence/budget-0.7.24-original. See RECOVERY-VALIDATION.json for this combined build.

# JC Budget 0.7.24 — Financing Payments and Spending Outlook

Updated in place from the saved 0.7.23 source. Both Budget editions are updated; JC Hub and unrelated plugins are unchanged.

## Financing payment view

Payments this month opens a dedicated read-only schedule view from Financing tracker. Select Today, This week, Next week, This month, Next month, Next 7/30/90 days, Custom dates or Overdue. Weeks run Monday through Sunday and next month is a calendar month, including year and leap-day boundaries. The exact dates are displayed. Custom ranges permit up to one year and validate both endpoints.

Filter by currency, financing provider (including unassigned legacy plans), and Unpaid/Paid/All status. The progress ring and totals follow those same filters: scheduled, paid and left to pay. Installments are grouped by date and show provider, plan, payment number, partial/overdue/paid status and exact amount. The final installment uses the existing exact-remainder calculation. Open an unpaid installment to record or match its remainder, or a paid installment to review its existing payment. Returning from payment entry or saving retains the selected filters. Closing returns to the tracker or Overview where opened. Viewing and filtering do not alter history or create expenses.

## Overview spending outlook

Overview now has a Spending outlook section in Orbit Flow and Slate Control. The four quick choices are This week, Next week, This month and Next month; the timeframe menu also offers Today, Next 7/30/90 days and Custom dates. All of this section's totals, category bars, ledger entries and financing/subscription lists follow the dates and currency shown. These relative dates are independent of the older historical-month selector used by other Overview cards.

Recorded expenses include posted manual entries, screenshots and CSV imports, less refunds, through today. Transfers and credit repayments are excluded. Category bars respect split allocations and refunds. Review recorded entries reveals the purchases; opening an entry uses existing transaction details and returns to the selected Overview period. Posted income and net recorded cash flow use the same dates and currency.

Pending / future entries totals pending expenses and future-dated posted expenses for the selected dates, without counting one entry in both. Food, Shopping, Other and custom categories are shown on their rows. These entries are not included in the recorded-expense total. To plan a purchase with the current transaction model, use Add expense with a future date and Pending status. Viewing forecasts does not post a pending purchase. Existing scanner review drafts must first be imported; unfinished drafts are not expenses.

Financing + subscriptions is the full scheduled agreement total for the selected dates: original financing installments, regular subscription charges and annual fees. It is a schedule total, including financing already paid, not new spending. Financing still due subtracts matched and acknowledged payments. Subscriptions from today counts future/today scheduled charges, not past forecasts. Paused/cancelled subscriptions and zero-amount trial reminders do not become expense forecasts. The coming list shows unpaid financing in the period (including overdue installments), plus subscription charges from today. Entries open the correct calendar month. View financing payments opens the same timeframe and currency, including custom ranges.

Recorded expenses, pending/future transactions and scheduled agreement totals are separate views and must not be added together: a subscription or financing schedule may describe a purchase already imported. Matching a bank expense to financing reduces that installment without creating another transaction. No similarity heuristic silently marks subscriptions paid or changes history. Bills and card statements remain available in Payment calendar; they are excluded from the financing/subscription subtotal to avoid presenting overlapping obligations as another spending total. Legacy tracker-only financing payment behavior is retained in Monthly leeway; the new recorded-expense total is specifically the posted transaction ledger.

Monthly leeway is higher on Overview with a visual reserved-cash bar. Its existing cash model remains unchanged: cash after unpaid financing and saved bills, while subscriptions and card statements are reviewed separately. The floating Add button, Orbit/Slate toggle, account orbit, collapsed Finance/Subscriptions groups, screenshot drafts and all 0.7.23 financing-entry improvements remain.

## Financing totals, dates and payment patterns

Enter the exact agreement total, first due date and final due date to fill a suggested payment frequency, regular amount and payment count automatically. The form offers alternative frequencies; choose the one on the lender agreement. Suggestions use integer cents and date anchors, not an APR estimate. A cadence ending naturally on the final date ranks ahead of one requiring an adjusted final period. Every candidate ends on the final date entered. Monthly dates anchor to the original day, including month-end and leap years. More payment patterns exposes the remaining supported frequencies.

The final installment is exactly the agreement total minus the preceding scheduled installments. For example, CAD 3,424.61 across 16 payments with a regular amount of CAD 214.04 gives 15 × CAD 214.04 and a final CAD 214.01. A larger final remainder is also allowed. New plans keep the payment count entered. If earlier installments already cover the total, the form explains that the amount or count must be reduced, rather than silently dropping installments.

Leave the final date blank to enter the amount, count and frequency manually. If the agreement total is blank, the purchase amount is used; if both are blank, regular amount × count is used. Enter the actual agreement total separately when it includes interest or fees. The purchase amount can be blank when the agreement total is entered.

Edit final payment is optional. It exposes the final amount and explicitly changes the agreement total to match the preceding installments plus that amount. Leave it off to preserve the lender's exact total and calculate the final remainder automatically. A blank or invalid final amount cannot silently save the previous amount. Existing money fields retain decimal detection and two-decimal formatting.

Existing plans without the new optional exactTerm/finalDue fields retain their original maximum-term schedules, even when they historically finished early. Editing a final amount explicitly adopts the actual number of installments. Saved payment amounts and dates are retained. A schedule change with existing payments requires the existing confirmation. If a proposed installment is smaller than payments already recorded against it, Save explains the conflict and leaves history untouched. Unsaved prior-paid ticks are kept while editing; ticks beyond a shorter new schedule are identified and omitted. Use Undo unsaved paid selections to clear only unsaved changes.

Suggestions and schedule edits do not create transactions, change debit balances or add expenses. Already-paid history and matching a bank expense keep their previous behavior, including avoiding double-counted expenses. Backups include the new date and exact-term fields, with safe defaults for old records.

## Inline groups in Accounts

Finance and Subscriptions now expand or hide their rows in Accounts. Finance provider headers show plan counts and remaining amounts by currency; tapping a header only toggles its inline plans and never opens a provider page. Individual plan rows show remaining balance, frequency and next due date, and open that plan's detail/payment/history screen. Editing a plan or its payment returns to the same individual plan; closing the plan returns to Accounts.

The Finance section can hide all providers as well. Provider groups start closed so the plan rows stay hidden until expanded. Unassigned legacy plans use their own inline group and keep all existing history. Expanded providers have separate Add plan and Edit provider controls. Adding or editing a provider from Accounts returns directly to Accounts, with no provider-manager detour. The existing advanced managers in More and the overview are retained.

Subscriptions starts closed and shows entry/active counts and active monthly equivalents (including yearly fees), with currencies kept separate. Expanding reveals individual subscription rows; only those rows open the editor. Add subscription stays available while collapsed. Opening/closing an editor keeps the list's expanded state.

Section/provider collapse states are independent and remembered locally across navigation and app recreation, like the existing bank collapse preferences. They are UI preferences, not ledger data and not part of ledger backups. Hiding rows does not hide, delete, reset or move financial records, change balances or create expenses. Bank totals and bank expansion behavior are unchanged. Both Orbit Flow / Arctic Night and Slate Control use the inline groups.

Items 4–6 from the previous update remain included: bulk screenshot categories with undo, calendar date pickers, and subscription price history with trial-ending reminders.

## Overview and payment calendar

Orbit Flow now opens with a compact account summary, account shortcuts and a Next 7 days agenda. Show account orbit restores the large Arctic Night illustration; Compact overview collapses it. This preference is saved and included in settings backups. Slate Control remains available and also has the agenda. Daily, weekly and monthly posted cash flow and the floating Add menu remain.

Payment calendar is available from the overview and More. It combines financing installments, subscription regular charges and annual fees, trial endings, saved bills and credit-card statement due dates. Select a month, day, currency, source and open/paid status. Entries open the existing financing payment, subscription, bill or statement screen; returning keeps the calendar month. Paid and partial financing and statement payments use existing ledger matches and tracking history. Subscription charges remain forecasts; the calendar does not infer that a subscription was paid from a similar bank transaction. Trial endings are zero-amount reminders, not assumed charges.

The agenda is a collection of separate obligations, not a new spending total. A bill, subscription, financing plan and card statement may overlap; they are not automatically merged or added to posted expenses. No transaction is created by viewing the calendar. Legacy card due dates without statement history are labelled forecasts.

## Ongoing financing setup

In Show already-paid installments, enter Number already paid and choose Mark first payments paid, or choose a Paid through date and mark payments through that date. Shortcuts add ticks to the existing installment preview. They do not erase other paid records. Undo unsaved paid selections clears this form's unsaved choices; individual ticks can still be changed before saving. Saved history stays until explicitly unticked or edited. The total, paid and remaining amounts follow the agreement schedule, including a smaller final installment.

Prior payments remain history only: they reduce financing outstanding without adding bank expenses or withdrawing cash again. Matched bank records and older tracker-only payment behavior are preserved. Weekly, biweekly (14 days), every 4 weeks, monthly, quarterly, semiannual and annual plans remain supported.

## Screenshot categories and dates

Bulk categories applies one built-in or custom category to selected, unsplit rows in one currency. Unselected entries and split allocations stay intact; duplicate warnings, row selection and payment matching are preserved. Undo bulk category change restores the preceding row categories and any unfinished detailed-editor category. That undo is available during the current review session; the chosen categories themselves persist with the saved draft after closing or reopening. Opening a detailed row editor or making an individual category change clears the previous bulk undo. Per-row pickers and Other defaults remain.

Choose date buttons now sit beside typed date inputs throughout manual entry, screenshot dates, financing, subscriptions, bills, statements, balances, export and maintenance. The picker preserves the actual calendar day using UTC conversion. Cancel closes only the date picker and leaves the existing value. Existing draft preservation, outside-tap protection, partial import recovery and two-decimal amount formatting remain.

## Subscription prices and trials

New subscriptions keep an initial dated price. Saving a change to the regular amount, annual fee, billing frequency or currency appends a price record. Legacy subscriptions keep their previous price with an unknown start date on the first change. Notes, status and date changes alone do not create price changes. The latest 24 records are shown in the editor; all records are retained in JSON/encrypted backups, up to 1,000 per subscription. Price history is an audit trail; the current configured price is used for schedule forecasts, while posted ledger expenses remain unchanged.

Track trial ending adds a separate trial date and optional trial-ending reminder, independent of regular-charge reminders. Choose the first paid charge date from the agreement; a regular charge cannot precede the trial end. Paused and cancelled tracking disables scheduled subscription reminders. A trial end does not charge money or cancel a provider membership. Android notification permission and device scheduling still apply.

## Compatibility and installation

The original signing key, package com.jc.tools.budget, bank parsers, shared core-ui/core-model source, saved ledger and previous Budget features are preserved. New optional JSON fields have safe defaults for existing data. Backups include compact layout preference, trial settings and full price history. Draft files remain private app data and are separate from ledger backups.

Choose one edition; both use version code 25 and are alternatives for the same installed app. Back up the ledger, then install your chosen edition over the existing Budget app without uninstalling it.

- Standalone: 0.7.24, Android launcher access without JC Hub authorization.
- Plugin: 0.7.24-plugin, existing JC Hub entry permission retained.

Certificate SHA-256: c005caad35587708ab9f4ee0f93d0d30f56044e42c5cb30e1baf5d423b76ccd0.

## Build

Open in Android Studio with JDK 17+, Android SDK 36 and build tools 36.0.0, resolve dependencies and run:

```powershell
.\gradlew.bat :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug :core-data:testDebugUnitTest :budget-feature:testDebugUnitTest
```

The original signing configuration is included. APK outputs are under tools/budget/build/outputs/apk/debug and tools/budget-standalone/build/outputs/apk/debug. Source, generated artwork, tests, rendered evidence and validation results are included; local SDK paths, build intermediates and dependency caches are excluded.

Physical Samsung S26 Ultra installation, live JC Hub launcher integration and physical notification delivery have not been exercised. The software emulator attempt previously failed while booting Android, before Budget could be installed; it is not counted as APK runtime validation.


## Validation

Both editions compiled successfully. All 193 tests passed (111 core-data, 82 Budget feature), with no failures, errors or skipped tests. New tests exercise week/month/year and leap-day boundaries, custom ranges, provider/currency/status filtering, partial/paid/overdue installments, manual/screenshot/CSV purchases, split categories, refunds, pending/future separation, annual subscription fees, matched-loan expense handling and history-only acknowledgments. UI tests cover the tracker button, payment/Overview return paths, retained filters, correct calendar months, custom-date/currency handoff and Slate empty/error states. The older cash-flow test now scrolls the full chart card into view before tapping its controls above the floating Add button. Existing parser, ledger, duplicate/import, category, subscription, calendar and inline-account tests remain included.

Both APKs passed signature verification with the original certificate, package/version checks, standalone launcher versus Hub permission checks, 16KB alignment verification and ZIP CRC checks. Rendered synthetic financing screens were inspected. Detailed checks and preserved/changed baseline file lists are recorded in evidence/validation-0.7.24.json. Test reports and successful build log are included. Robolectric screen tests do not constitute physical APK runtime validation. Physical Samsung S26 Ultra installation, live Hub integration and notification delivery remain untested.

## APK SHA-256

- JCBudget-0.7.24-Plugin.apk: 15262ed1161599b2a3e9cf468fa1fe4e611ba1e9d5eefed413a19dc965f13dc3
- JCBudget-0.7.24-Standalone.apk: f3d0e408c970327c24ab882c9a5ef71aaf545e0805bd4eae8db8834eda08d877
