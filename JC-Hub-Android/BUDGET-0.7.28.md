# JCBudget 0.7.28 — Compact layout

Confirmed baseline: JCBudget-0.7.27-Source.zip, selected by the user on December 15, 2026. This is a Budget-only update, version code 29. Historical Hub and Vault sources are included to keep the workspace complete; they were not changed or packaged as APKs. Do not build or install unrelated modules or historical bundled installers.

Overview now presents compact account totals, one Income & expenses section with a single date/view/currency filter row, and a condensed monthly leeway summary. Financing and subscriptions open through two small buttons. Bank accounts, insights/categories, leeway breakdown, upcoming payment rows and transaction weekly charts expand on demand. Detailed chart/calculation explanations and recorded category/entry lists remain available. Bank and transaction rows use smaller icons and spacing. Dates are small text separators. Add lives in reserved header space and cannot float over ledger rows or amounts.

Actual is posted activity through today; Projected is the existing estimate including uncovered forecasts. Changing a view/filter or expanding a section does not create transactions. All financial calculations, database/storage formats, imports, matching, duplicate detection, statements, backups and preferences remain from 0.7.27. The optional account orbit remains available under Bank accounts > Account display with its existing saved compact/expanded preference.

Install the standalone or plugin edition over the existing Budget app. Both use com.jc.tools.budget, code 29 and the original signing key; they are alternatives for the same installed app. Standalone retains its launcher and authorization behavior. No uninstall, reset or downgrade is required. Source does not include phone saves. If an installed Budget build is newer than code 29 or has a different certificate, retain it and recover that baseline rather than uninstalling.

Build using JDK 21, Gradle 8.14.3, Android SDK 36 and Build Tools 36.0.0. Set local.properties sdk.dir for your machine.

```
./gradlew :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug
./gradlew :core-data:testDebugUnitTest :budget-feature:testDebugUnitTest
```

See BUDGET-COMPACT-VALIDATION.json for final results. Synthetic financial data only is used in renders/tests. Automated Robolectric rendering is not physical-phone installation or testing. The six screenshot filenames in the handoff were not found by exact saved-file searches; this pass uses the user's detailed layout description and the actual 0.7.27 source.
