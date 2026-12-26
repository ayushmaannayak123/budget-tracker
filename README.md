# Budget Tracker

An Android app that tracks your spending on its own. It reads the bank and UPI messages your phone already receives, works out what you spent and where, and warns you before you go over budget. Everything stays on the phone: the app does not even ask for the internet permission.

**[Download the latest APK](https://github.com/ayushmaannayak123/budget-tracker/releases/download/latest/BudgetTracker.apk)** (Android 8.0 or newer). It is a debug-signed build, so Android will warn about an unknown developer.

**Main features**

- Picks up spends automatically from bank SMS and from Google Pay, PhonePe, Paytm, BHIM and Amazon Pay notifications
- Monthly budgets, overall or per category, with an alert before you cross the limit
- Compares which UPI app is earning you the most cashback
- Scam detector that runs on the phone, using a rule engine plus a small character n-gram model (about 64 KB)
- Encrypted backup (AES-256-GCM), CSV export, savings goals, recurring payments and a home screen widget

**Built with** Kotlin, Jetpack Compose, Room and WorkManager. The scam model is trained in Python and runs in plain Kotlin with no ML library.

## How to open and run

1. Install **Android Studio** (Koala or newer).
2. Clone this repo and open the folder as a project — Android Studio will detect it via
   `settings.gradle.kts` and sync Gradle automatically (needs internet the first time, to
   download Gradle + dependencies).
3. Connect your Android phone via USB with **USB debugging** enabled (Settings > About phone >
   tap "Build number" 7 times > Developer options > USB debugging), or use an emulator for testing
   (note: emulators can't receive real SMS/notifications, so use a real phone to test auto-detection).
4. Click **Run** ▶ in Android Studio, select your device, and it installs directly — no Play Store
   needed since `allowBackup` is off and there's no signing/publishing step required for sideloading.

## First-run setup on your phone

The app will ask for two things on first launch:

1. **SMS permission** — a normal Android runtime permission dialog.
2. **Notification access** — this is a special permission Android does NOT allow apps to request
   via a popup. The app will open the system settings page for you
   (Settings > Apps > Special app access > Notification access); you need to find "Budget Tracker"
   in that list and toggle it on manually.

You can skip both and just add transactions manually from the **Transactions** tab if you'd rather
not grant them yet.

## What's implemented

- **Auto-capture**: `NotifListenerService` reads notifications from Google Pay, PhonePe, Paytm,
  BHIM, Amazon Pay, and a couple of common bank apps. `SmsReceiver` reads incoming SMS. Both funnel
  into one shared parser.
- **`TransactionParser`**: regex-based extraction of amount, debit/credit, and merchant name from
  free-form bank/UPI text. This is the piece you'll want to tune the most — see below.
- **Categorization**: `MerchantCategorizer` maps merchant names to categories via keyword rules,
  tuned to your apps specifically:
  - **Food Delivery**: Zomato, Swiggy
  - **Quick Commerce**: Zepto, Blinkit, Instamart, Milkbasket, BigBasket
  - **Cab & Rides**: Uber, Ola, Rapido, Toing
  - **Entertainment**: BookMyShow, District, PVR, INOX
  - plus Travel, Shopping, Subscriptions, Bills & Utilities, Health, Cash Withdrawal, Other
- **App-wise spending** (Transactions/App tab): separate from category totals — shows spend
  broken down by the exact merchant (Zepto vs Blinkit vs Instamart individually, not lumped
  together), even though they all roll up into "Quick Commerce" on the Dashboard.
- **Time-period summary** (Summary tab): toggle between Today / This Week / This Month / This
  Year to see total spend and category breakdown for that window.
- **Budgets**: set an overall and/or per-category monthly limit with a configurable alert
  threshold (default 80%). Alerts fire as a local notification the moment a new debit crosses
  the threshold, plus a backup check every 6 hours via WorkManager in case the app process was
  killed and missed a live event.
- **Cashback comparison**: lives on the Dashboard now as its own tappable card (moved out of the
  bottom nav to make room), showing this month's total — tap it to see the full breakdown by
  UPI app/bank.
- **Manual entry, edit, and delete**: add a transaction by hand — pick Cash / Card / UPI as the
  payment method, override the auto-suggested category if needed. Tap any transaction in the list
  to edit it (fix a wrong amount, rename the merchant, change category/type — useful when the
  parser mislabels something), or long-press to delete it outright.
- **Budgets can be removed**: once set, a budget shows "Edit Budget" and "Remove" — Remove
  deletes it instantly with an Undo snackbar, reverting that category back to unset.
- **Dashboard is clickable**: tap the total-spend card to jump straight to Transactions (History);
  tap any category row to see just that category's transactions, filtered automatically.
- **Bottom nav always goes where you tap**: tapping any tab clears the whole navigation stack
  first, so tapping Home from deep inside Settings (or any sub-screen) reliably lands you on the
  Dashboard in one tap — no more needing the back button first.

## What's on the Dashboard

Top to bottom: an unreviewed-scam-alerts banner (if any), the total-spend hero card (tap to see
all transactions), an optional Net card (money in vs out, if that feature's on), a Cashback card
(tap to see the full breakdown), an optional "owed to you" card (split expenses), an optional
subscriptions card, then the category breakdown (tap any category to see just those
transactions).

## Privacy / "can someone leak my data" — what's actually in place

- **No internet permission at all.** The manifest never declares `INTERNET`. This isn't just a
  setting that could be toggled off — the app is not allowed by Android to open any network
  connection, period. There is no server it could send data to even if the code tried.
- **`allowBackup="false"`** — your data can't be pulled out via `adb backup` or included in a
  cloud/device-transfer backup.
- **`FLAG_SECURE`** on the main window — blocks screenshots and screen recording of the app, and
  shows a blank thumbnail in the Android "recent apps" switcher instead of your transaction list.
- **App-open lock** — on launch, the app asks for whatever screen lock you already use
  (fingerprint/face/PIN/pattern) via Android's BiometricPrompt, before showing any data. If your
  phone has no lock screen configured, there's nothing to check against, so it skips straight in.
- Data lives in a local SQLite (Room) database inside the app's private storage, which other apps
  can't read without root access.

These cover the realistic risk (someone else picking up your unlocked phone, a screenshot shared
by accident, a backup extraction) — not a substitute for keeping your phone's own lock screen
enabled, which the biometric gate depends on.

## Optional features (Settings)

Tap the gear icon in the top bar to open **Settings**. Every one of these is **off by default**
and the core app (transaction capture, budgets, alerts, Dashboard, Summary, App-wise, Cashback)
works fully with all of them off — nothing below is required.

1. **Subscription detector** — flags merchants you've paid a similar amount to 2+ times in the
   last ~95 days as likely recurring (Netflix, gym, rent). Shows as a card on the Dashboard.
2. **Spending projection** — on the Summary tab (Month view), estimates your month-end total
   based on your current daily pace.
3. **Month-over-month comparison** — on the Summary tab (Month view), shows how this month's
   spend compares to last month, both overall and per category.
4. **CSV export** — adds an "Export transactions as CSV" button in Settings; shares the file via
   Android's normal share sheet (save to Drive, email to yourself, etc).
5. **Search & filter transactions** — adds a search icon to the Transactions tab to filter by
   merchant or category.
6. **Split / shared expenses** — adds "shared expense" fields to manual entry (who it's split
   with, how much they owe you), and an "Owed to you" card on the Dashboard. No settling
   mechanism yet — it just tracks the running total; mark it resolved by deleting/editing the
   entry once you're paid back.
7. **Home screen widget** — add the widget to your home screen as usual (long-press home screen →
   Widgets → Budget Tracker) to see this month's total spend at a glance. No separate toggle —
   placing the widget is itself the opt-in, and it refreshes automatically after each new
   transaction and every ~6 hours in the background.
8. **Notes on transactions** — adds an optional free-text note field to manual entries.
9. **Daily spending limit** — a separate limit from your monthly budgets, with its own alert;
   set the amount right there in Settings once enabled.
10. **Encrypted backup & restore** — export all your data (transactions, budgets, cashback) as a
    single AES-256-GCM encrypted file, protected by a passphrase you choose on the spot. The
    passphrase is never stored anywhere — if you forget it, the backup can't be decrypted by
    design. Restore is additive (inserts rows), so it's meant for restoring onto a fresh install
    rather than repeated merging.
11. **Editable categorization** — Settings → "Manage categorization rules" lets you teach the app
    merchant → category mappings from your phone (e.g. "starbucks" → Food Delivery) without
    touching code. These are checked before the built-in keyword list, so they can also correct
    a wrong built-in guess.
12. **Savings goals** — separate from budgets (which cap spending), track progress toward
    something you're saving for. Settings → "Manage savings goals" to create one and log savings
    against it over time.
13. **Spending heatmap** — a calendar-grid view of daily spend for the current month, on the
    Summary tab (Month view). Darker = more spent that day; today is highlighted.
14. **Daily summary notification** — a once-a-day notification with what you spent that day.
15. **Scam detector** — see the dedicated section below. The one exception to "off by default":
    this defaults to **ON** since it's safety-relevant.
16. **Recurring payments** — set up a fixed monthly payment you make in cash (rent, milkman,
    driver salary...) once, and it logs itself automatically each month on the day you choose —
    no need to re-enter it every time. Checked periodically in the background (piggybacking on
    the same worker that checks budgets), so it still logs even if you don't open the app that
    day. Also has a manual "Log now" button per payment for whenever you want to log it on the
    spot. Settings → "Manage recurring payments".
17. **Amount threshold filter** — only count transactions below a set amount toward totals,
    budgets, and charts. Useful for excluding large one-off transfers (a rent lump sum, a big
    one-time transfer) from your regular spending picture without deleting them from your
    history. Applies uniformly to both money out and money in — set it once in Settings and it
    affects the Dashboard, Summary, App-wise spend, and budget alerts consistently.
18. **Net expenses view** — adds a "Net Expenses" card to the Summary tab showing money spent,
    money received, and the net difference for whichever period you're viewing. Respects the
    amount threshold filter if that's also on.

All eighteen live behind `FeatureFlags` (`data/FeatureFlags.kt`), a small SharedPreferences-backed
store — if you want to add a nineteenth, follow the same pattern: a flag there, gate the
UI/logic behind `FeatureFlags.yourFlag.value`, add a toggle row in `SettingsScreen.kt`.

**Defaults**: most features are off; **Spending projection, Month-over-month comparison, Search &
filter, Notes, Scam detector, Scan all app notifications, Spending heatmap, and Net expenses
view** default ON.

## Renaming a detected vendor/sender (always on, not a toggle)

Auto-captured transactions sometimes show a cryptic detected identifier (a phone number, a VPA
fragment, "Unknown") instead of a real name. Tap any transaction in the Transactions tab and
edit its name — this doesn't overwrite the raw detected identifier, it saves a rename ("alias")
keyed to that identifier instead. That means:

- The new name shows up on **every past transaction** from that same sender immediately.
- **Future transactions** from the same sender show the new name automatically too.
- The original detected identifier is never lost — a small pencil icon appears next to any
  renamed entry, with "originally \"...\"" shown underneath it.

This only applies to auto-captured transactions (SMS/notification origin), since those are the
ones with a real underlying identifier to key off; manually-added transactions just edit their
name directly, since there's no future auto-detection to apply a rename to.

See all your renames, or revert one back to the original detected name, via Settings →
"Manage renamed vendors" (this is a plain management link, not a toggle — renaming is core
functionality, always available, not an optional feature).

### The "Unknown" special case

`TransactionParser` tries, in order, to extract a real per-sender identifier: a name from
connector phrases ("to X", "from X"), then a VPA (`name@bank`) anywhere in the message, then a
10-digit phone number. Only if none of those are found does it fall back to the generic string
`"Unknown"` — and since that fallback is shared by every message where extraction failed, it is
**never** treated as a real identifier: renaming a transaction that's still showing "Unknown"
only renames that one transaction, not every other unrelated "Unknown" one. The dialog tells you
this explicitly when it applies.

If a real person keeps showing as "Unknown" because an earlier, weaker version of the parser
missed their identifier, Settings → "Re-scan 'Unknown'" re-runs the *current* parser against
every stored "Unknown" transaction's original message text and backfills a real identifier
where one can now be found — no need to manually edit each one. Worth running after any app
update that touches `TransactionParser.kt`.

## Scam Detector

Scans incoming SMS and payment-app notifications for likely scams — OTP/KYC phishing, fake
refunds, lottery scams, fake customer support, delivery-fee scams, job scams, account-suspension
threats — in any language, even if the sender uses obfuscation (homoglyphs, leetspeak, spacing
tricks) to dodge simple keyword filters. Flagged messages show up in **Scam Alerts** (reachable
from a warning banner on the Dashboard when there's something unreviewed, or via Settings), with
a plain-language explanation of what tripped it. High-risk hits also fire an immediate
notification.

### Architecture: two engines, fused

1. **Normalization layer** (`scam/TextNormalizer.kt`) — Unicode NFKC + homoglyph folding
   (Cyrillic/Greek lookalikes, leetspeak digit-substitution) + whitespace collapsing, run before
   anything else sees the message. This is what defeats most obfuscation attacks before either
   engine below even runs.
2. **Rule engine** (`scam/ScamRuleEngine.kt`) — deterministic multilingual keyword/pattern
   matching (credential requests, urgency language, threats, financial lures, impersonation,
   links), plus a structural heuristic (action-request + pressure-language combo is the classic
   scam shape). No training data needed, so it catches genuinely novel wording immediately —
   this is deliberately the engine responsible for covering the classifier's weak spot (see
   below).
3. **Char n-gram classifier** (`scam/ScamNgramClassifier.kt`) — a small linear model trained
   offline (see `scam_detector_training/`) and reimplemented as pure Kotlin arithmetic (hashing
   + dot product, ~64KB model, no ML runtime dependency, no `INTERNET` permission needed).
4. **Fusion** (`scam/ScamDetector.kt`) — combines both scores, weighted toward whichever engine
   is more confident, into a final LOW/MEDIUM/HIGH risk level. LOW isn't stored at all (keeps
   the alerts list meaningful); MEDIUM is logged for review; HIGH also fires a notification.

### What the training found (see `scam_detector_training/eval_report.md` for exact numbers)

Trained and evaluated on a synthetic, template-generated dataset across 12 languages (Hindi,
Bengali, Tamil, Telugu, Swahili, Tagalog, Indonesian, Spanish, Portuguese, Russian, Turkish,
Arabic — **LLM-generated transliterations, not native-speaker-verified**, see the training
README for the honesty caveat on data quality). Headline finding: the char n-gram model is
consistently more robust to obfuscation once trained (smaller accuracy/F1 drop under adversarial
perturbation than a word-level baseline), but generalizes somewhat less well to completely
unseen phrasing than the word model does. That's exactly why it's paired with the rule engine
rather than shipped alone — the rule engine's job is catching wording the classifier hasn't seen
enough of; the classifier's job is catching obfuscated variations of things it has seen.

### The notification-scanning scope decision

By default, notification-based scanning is restricted to the same finance-app allowlist used
for transaction capture (Google Pay, PhonePe, etc.) — scam SMS are already fully covered
separately, since `SmsReceiver` processes every incoming SMS regardless of sender. There's a
separate, explicitly off-by-default toggle in Settings ("Scan all app notifications") that
extends scanning to every app's notifications, since that's a meaningfully bigger privacy
footprint (visibility into every notification on the phone) than anything else in this app —
worth turning on deliberately, not by default.

### Known limitations

- Training data is synthetic and template-generated, not real-world scam messages — treat the
  eval numbers as indicative, not a guarantee of real-world accuracy.
- Translation quality varies by language (see the training README); Arabic is the least certain.
- This flags *likely* scams for your own judgment — it's not a substitute for never sharing an
  OTP/PIN with anyone, ever, regardless of what an app tells you.
- No live/automatic retraining on-device — improving the model means periodically exporting
  reviewed feedback (Settings → "Export labeled feedback for retraining"), running
  `scam_detector_training/ingest_feedback.py`, retraining offline, and updating the bundled
  asset in a future build. Marking alerts "confirmed scam" / "not a scam" doesn't change the
  model's behavior immediately — it accumulates real labeled data for the next retrain.

## Data model note

The `transactions` table has a few nullable/default-false columns for the notes and
split-expense features (`note`, `isShared`, `sharedWith`, `splitAmountOwedToMe`). There are also
new `savings_goals`, `scam_alerts`, and `recurring_payments` tables. The database version has
bumped accordingly (currently v5) and uses `fallbackToDestructiveMigration()`, meaning
**updating from an older build wipes local data** — export a CSV/encrypted backup first if you
already have real data in there you want to keep.

Vendor renames (aliases) live in their own SharedPreferences store (`VendorAliases`, separate
from the database), so they survive independently of the transactions table — a database wipe
from a future schema bump won't erase your renames.

## UI/UX notes

- Payment method on manual entries defaults to **Cash** (since that's usually why you're adding
  one by hand); editing an auto-captured transaction defaults its payment method to **UPI**
  instead of incorrectly falling back to Cash, since it clearly came through a bank/UPI app.
- All amounts display with 2 decimal places.
- Budget progress bars use three colors based on how much is left: **blue** (plenty), **orange**
  (≥75% used), **red** (≥95% used or over).
- Once a budget is set for a category, it shows a compact "already set" summary with an
  **Edit Budget** button instead of the input form; saving shows an inline "✓ Saved" confirmation
  directly on the row itself (immediate, not dependent on the DB write finishing) plus a
  "Budget saved successfully" snackbar as a secondary confirmation.
- Deleting a transaction (long-press) is instant with an **Undo** snackbar, rather than a
  confirm-first dialog.

Every bank and UPI app phrases its SMS/notifications slightly differently, and this will be the
main thing you tweak over the first couple weeks of real use. `TransactionParser.kt` currently
handles patterns like:

- `"Rs.500 debited from A/c XX1234 to VPA zomato@icici"`
- `"You paid Rs 150 to Swiggy using UPI"`
- `"Cashback of Rs 20 credited to your Google Pay account"`

To improve accuracy for your specific bank/apps:

1. Temporarily log unmatched messages — in `TransactionParser.parse()`, the `ParsedResult.NoMatch`
   branch is where messages that didn't match anything land. Add a `Log.d(...)` there while testing
   to see real examples from your phone.
2. Add new keywords to `debitKeywords` / `creditKeywords` / `cashbackKeywords`, or tweak
   `merchantPattern` if your bank phrases things differently (e.g. "at STORE NAME" instead of
   "to STORE NAME").
3. Add your merchants to `MerchantCategorizer.kt`'s `rules` list to get better categorization —
   it's a simple keyword list, easy to extend.
4. Add your bank's/app's package name to `NotifListenerService.relevantPackages` and
   `SourceAppMapper` if it's not already listed, so its notifications actually get read.

## Known limitations (by design, worth knowing)

- **No real UPI wallet "connection"** — there's no public API that lets a third-party app read
  GPay/PhonePe/Paytm transaction history directly. This app works entirely by parsing the
  SMS/notification text those apps and your bank already send you, which is the same approach
  commercial budget apps use under the hood.
- **Parsing accuracy depends on tuning** — expect a few missed or misparsed messages until you've
  extended the patterns for your specific banks/apps (see above).
- **Not Play Store ready** — broad SMS access like this would fail Play Store's policy review for
  public apps; this build is intentionally meant for sideloading on your own device only.
- **Single-device, single-user**: data lives in a local SQLite DB with no sync. To move it to
  another phone, use the encrypted backup and restore in Settings.

## Suggested next additions

- A "top merchants" or "biggest spend day" insight card on the dashboard.
- Dark mode toggle (currently follows system setting).
