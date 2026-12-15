# Decision records (ADRs)

Each file records one decision that shapes how future work is done. They exist so a fresh Claude session (or a future you) doesn't silently undo a decision whose reason isn't visible in the code.

## Rules

- **One sequence.** Files are `NNNN-kebab-title.md`, numbered in order regardless of type. The `Type:` line says whether it's a `product` or `technical` decision. Cite as `ADR-NNNN`.
- **Before working in an area, read the ADRs for it** (scan the index below).
- **If a request contradicts an ADR**, name the ADR and its reasoning and get the owner's confirmation before proceeding. If the decision changes, write a new ADR that supersedes the old one.
- **Accepted ADRs are not rewritten.** Only the Status line changes (`superseded by ADR-NNNN` or `amended by ADR-NNNN (<clause>)`), plus typo-level corrections.
- **New ADR when** a PR introduces a new default, a chosen library/pattern, or a non-obvious behaviour rule. Routine fixes don't need one. Copy `template.md`, take the next number, add it to the index.

## Index

| ADR | Type | Decision |
|---|---|---|
| [0001](0001-android-native-kotlin-compose.md) | technical | Android only, native Kotlin + Jetpack Compose |
| [0002](0002-local-only-no-account.md) | product | Local-only data; no account, server, bank connection or analytics |
| [0003](0003-no-internet-permission.md) | technical | No `INTERNET` permission, enforced by CI |
| [0004](0004-licence-and-contributions.md) | product | PolyForm Noncommercial; brand reserved; no outside code contributions |
| [0005](0005-price-tiered-cooling-off.md) | product | Price-tiered cooling-off; price edits only extend it (the wait runs only in a priority slot, amended by ADR-0049) |
| [0006](0006-soft-lock-early-purchase.md) | product | Soft lock: early purchase allowed with friction, always logged |
| [0007](0007-parallel-lifecycle-derived-stage.md) | product | Waiting and saving in parallel; Ready = cooled + reflected + funded; stage derived (superseded by ADR-0049) |
| [0008](0008-need-fast-path.md) | product | `NEED` items skip cooling-off and reflection, still logged (pool clause amended by ADR-0044) |
| [0009](0009-reflection-after-capture.md) | product | Reflection after capture, required before Ready, includes reasons against |
| [0010](0010-monthly-allowance-earmarks.md) | product | Discretionary money = auto-accruing monthly allowance; savings are earmarks |
| [0011](0011-priorities-head-to-head.md) | product | 1–5 priority slots (default 3); new items win a slot head-to-head (a slot also starts the wait, amended by ADR-0049) |
| [0012](0012-neutral-decided-against.md) | product | "Decided against" shown neutrally; no streaks, trophies or celebration |
| [0013](0013-reasons-before-images.md) | product | While cooling off: reasons first, image de-emphasized, no "open in shop" button |
| [0014](0014-notification-rules.md) | product | Max one notification a day; "Still want it / Let it go"; never money or deals |
| [0015](0015-capture-methods.md) | product | Capture via share sheet + quick add; widget later; no app interception |
| [0016](0016-languages-en-de.md) | product | English + German from day one |
| [0017](0017-tech-stack.md) | technical | Hilt, Room, Navigation 3, WorkManager, Spotless/ktlint, Roborazzi; pure domain module |
| [0018](0018-money-and-time.md) | technical | Money as `Long` minor units; time from an injected `Clock`, calendar-day arithmetic |
| [0019](0019-room-explicit-migrations.md) | technical | Room: explicit migrations only, hard crash if missing, schemas committed |
| [0020](0020-workflow-main-only-single-session.md) | technical | `main` only; one issue per PR; one session implements; human merges |
| [0021](0021-cloud-build-environment.md) | technical | Cloud builds: SDK in the environment setup script, project config in a SessionStart hook |
| [0022](0022-monetization-deferred.md) | product | Free for now; monetization decided later |
| [0023](0023-licence-rule-shipped-dependencies.md) | technical | Licence rule (Apache/MIT/BSD) covers shipped dependencies; test and build tools exempt (notices and check amended by ADR-0053) |
| [0024](0024-branch-naming.md) | technical | Branches: session's assigned `claude/*` branch, else `claude/<N>-<kebab-title>` |
| [0025](0025-build-checks-in-build-logic.md) | technical | Project-specific build checks are tested Gradle plugins in the `build-logic` included build |
| [0026](0026-application-id.md) | technical | applicationId `io.github.locngu.beforeyoubuy` (scheme `io.github.locngu.<codename>`); changeable until the first Play upload |
| [0027](0027-money-formatting-and-input.md) | technical | Money formatting/parsing in `:core:domain`; input accepts `.` or `,` as decimal separator (display amended by ADR-0034) |
| [0028](0028-calm-fixed-theme.md) | product | Calm fixed palette, no dynamic colour, no urgency colours, identical Buy/Reject buttons |
| [0029](0029-github-releases-signed-apk.md) | technical | Signed APKs on GitHub Releases for tags `vX.Y.Z` on `main`; version from the tag; one release key, later also Play's app signing key |
| [0030](0030-release-button.md) | technical | Releases start from the Release workflow's "Run workflow" button on `main`; it tags only after a successful build |
| [0031](0031-tier-changes-apply-to-waiting-items.md) | product | Changed cooling-off tiers also apply to items still cooling off, in both directions (against the time already waited, amended by ADR-0049) |
| [0032](0032-storage-layout-and-defensive-reads.md) | technical | Storage: reasons against as JSON, append-only decisions, compare-and-set item writes, preference defaults computed on read |
| [0033](0033-policy-in-room-currency-relabel.md) | product | Currency and tiers stored with the items (one transaction for tier changes); changing the currency relabels every amount |
| [0034](0034-whole-units-in-display.md) | product | Amounts shown in whole units, rounded (`20 €` for 19,99 €); storage, input and sums stay exact (savings rules compare shown amounts, amended by ADR-0046) |
| [0035](0035-quick-add-form-behaviour.md) | product | Quick add: errors once a field held text, keyboard Done saves, closing discards the draft (snackbar and price hint amended by ADR-0049) |
| [0036](0036-share-capture-over-the-sharing-app.md) | product | Share capture: quick add over the sharing app, toast on save, cursor in the price, shop-named fallback, tracking removed (toast wording amended by ADR-0049) |
| [0037](0037-viewmodels-per-nav-entry.md) | technical | ViewModels are scoped to their Navigation 3 entry; per-item screens use assisted injection |
| [0038](0038-item-photos-in-app-storage.md) | technical | Item photos: Photo Picker, re-encoded JPEG copies (≤ 1600 px, no metadata) in app storage, unreferenced files swept at app start |
| [0039](0039-reflection-flow-behaviour.md) | product | Reflection flow: answers stored as typed, required questions can't be skipped, back leaves, opens at the first missing required question |
| [0040](0040-decision-screen-behaviour.md) | product | Decision screen: Buy/Reject pair + Wait when Ready or a need, else Reject + "Decide early…"; waited items in their own group; purchases dated back via `decidedAt`; reject note in `decisions.note` (Home's "To decide" amended by ADR-0043, "What else this money could do" by ADR-0048, parked wants and the "Looking again later" group by ADR-0049) |
| [0041](0041-history-behaviour.md) | product | History: one period filter for both tabs; "Want it again?" adds a fresh want (same facts, no answers, never a need); delete only on purpose, with a confirm |
| [0042](0042-notification-behaviour.md) | product | Notifications: waiting periods before nudges; per-item log in Room; daily check around 10:00 via WorkManager; permission asked once after the first item; "Let it go" removes the notification silently (only priorities are notified about, amended by ADR-0049; not for a wait complete when the slot came, ADR-0050) |
| [0043](0043-home-behaviour.md) | product | Home: "To decide" = due for decision + waits ended without answers; Wishlist/History linked from Home (no bottom bar); no Settings entry until #26; M2 sections as quiet placeholders (money placeholder amended by ADR-0045, "Saving for" by ADR-0046 and ADR-0052, "To decide" and the next waiting period by ADR-0049, the Settings entry by ADR-0054) |
| [0044](0044-needs-outside-the-fun-money.md) | product | Needs always count as funded, never use the discretionary pool, and have no budget; amends ADR-0008 |
| [0045](0045-fun-money-pool-behaviour.md) | product | Fun money: first credit on the next accrual day, days 1–28, catch-up once per month, changes from the next accrual, append-only ledger, calm labels, setup screen from Home |
| [0046](0046-savings-per-item-behaviour.md) | product | Savings per item: "Wants need their price set aside" switch (on; never without fun money), only active wants hold money, one purchase entry per want purchase, release when marked as need, "set aside" wording, Home's "Saving for" (Home amended by ADR-0047 and ADR-0052, setting aside needs a slot by ADR-0049) |
| [0047](0047-priorities-behaviour.md) | product | Priorities: wants only (marking one a need takes it out), ranks without gaps, "Remove from priorities", "Make priority" on detail and wishlist rows, head-to-head stored once at the end, slot count with the policy (dialog lists who goes back), Home's "Saving for" becomes the priorities; amends ADR-0046 (wishlist layout amended by ADR-0049, label "Make it a priority" by ADR-0051, Home without priorities by ADR-0052) |
| [0048](0048-opportunity-cost-behaviour.md) | product | Opportunity cost: delay to a priority, share of the top other priority, months of fun money, cheapest items combined (in that order, one each); needs get only the price comparisons; delay by rank-order funding; "Don't buy — keep … for your X (#k)" only from a top line about a priority; detail shows two lines; amends ADR-0040 |
| [0049](0049-only-priorities-wait.md) | product | Only priorities wait: the wait runs only while a want holds a priority slot and pauses (never resets) when it loses it; new wants are parked on the wishlist; only priorities can be Ready, get money and be notified about; "Decide early…" is the only way to buy a parked want; wishlist = Priorities, Needs, Wishlist; supersedes ADR-0007 |
| [0050](0050-waits-in-priority-slots.md) | technical | Waits in priority slots: days to wait, days waited, running start and end stored per item; a part of a day dropped on pause; version 7 adds columns only and migrates with the injected clock; no "waiting period over" for a wait complete when the slot came |
| [0051](0051-wishlist-screens-for-parked-wants.md) | product | Screens for parked wants: "Make it a priority" everywhere, the Priorities section always shown (with a hint while empty), wishlist rows and detail show how much of the wait is done instead of a stage, a parked want's "Set aside" is a line (plus "Take back" while it holds money), snackbar action after adding a want; amends ADR-0047's label |
| [0052](0052-home-priorities-always-shown.md) | product | Home always shows "Priorities" (by rank; without priorities the wishlist's hint "Make a want a priority to start its waiting period."); "Saving for" and its lines go; a parked want is never listed, even with money set aside; amends ADR-0043, ADR-0046 and ADR-0047 |
| [0053](0053-licence-notices-in-every-apk.md) | technical | Every APK carries third-party licence notices generated by AboutLibraries (offline, texts committed, own copies for MIT/BSD and NOTICE files); `checkDependencyLicences` in `verify` checks that file lists the whole runtime classpath and enforces Apache-2.0/MIT/BSD on it, with a reviewed allow-list for unrecognised POMs; amends ADR-0023 |
| [0054](0054-settings-screen-behaviour.md) | product | Settings: a gear on Home's top bar; rows to the fun money screen and the slots dialog; notification switches with a line and the system page when the phone blocks them; language in the system settings (Android 13+) or "Follows the system language"; About says "source available", links the PolyForm licence and the source, states the privacy facts; amends ADR-0043 |
| [0055](0055-backup-export-import-and-auto-backup.md) | technical | Backup: one zip (`backup.json` + photos), own DTOs, replace-all import checked completely before anything changes and committed in one transaction, newer `formatVersion` refused; Auto Backup includes the database and DataStore, photos only in device transfer |
| [0056](0056-warmth-without-a-score.md) | product | Warmth without a score: a plain Buy confirms "You waited N days for this. Enjoy it."; "Let go" names the priority the money stays for; History gets a counts-only summary line (plain buys waited for · let go); amends ADR-0012, ADR-0040, ADR-0041 |
