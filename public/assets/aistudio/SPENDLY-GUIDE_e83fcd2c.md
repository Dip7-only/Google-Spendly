# SPENDLY

A private, single-user, offline expense manager for Android, built with Flutter.
Pure-black AMOLED interface with antique-gold accents, local SQLite storage,
encrypted notes, rule-based spending insights, budgets, savings goals, CSV
import, CSV/PDF export and encrypted local backups.

- **App name:** SPENDLY
- **Package / application ID:** `com.spendly.personal`
- **Version:** 1.0.0 (versionCode 1)
- **Minimum Android:** 8.0 (API 26)
- **Currency:** ₹ (Indian Rupee) by default, with a few other display currencies
- **Network:** none. The release manifest has no `INTERNET` permission.

---

## 1. Quick start (build the APK on your own machine)

You need Flutter 3.35 or newer (built and analysed here with **Flutter 3.50.1 /
Dart 3.14**), JDK 17 or newer, and the Android SDK with platform 36.

```bash
cd spendly
flutter pub get
flutter analyze          # expected: no errors, no warnings
flutter test             # 46 unit + widget tests
flutter build apk --release
```

The APK lands at:

```
build/app/outputs/flutter-apk/app-release.apk
```

Install it on the phone (USB debugging on):

```bash
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

Or copy `app-release.apk` to the phone and open it (allow "install unknown
apps" for your file manager).

### If the icon tree-shaking step complains

All `IconData` values in this project are `const` (see
`lib/core/constants.dart`), so tree-shaking works. If you add an icon from a
dynamic code point yourself and the build refuses, run:

```bash
flutter build apk --release --no-tree-shake-icons
```

---

## 2. Build the APK with GitHub Actions (no local Android setup)

A ready workflow is included at `.github/workflows/build-apk.yml`.

1. Create an empty repository on GitHub (private is fine).
2. Push this folder to it:

   ```bash
   cd spendly
   git init
   git add .
   git commit -m "SPENDLY 1.0.0"
   git branch -M main
   git remote add origin https://github.com/<your-user>/<your-repo>.git
   git push -u origin main
   ```

3. On GitHub open **Actions → Build SPENDLY APK → Run workflow**
   (it also runs automatically on every push to `main`).
4. When the run is green, open the run and download the artifact
   **`spendly-release-apk`**. Unzip it — inside is `app-release.apk`.
5. Transfer that APK to the phone and install it.

The workflow runs `flutter pub get`, `flutter analyze`, `flutter test` and
`flutter build apk --release`, then uploads the APK. If any of those steps
fails, no artifact is produced — a green run means the APK really was built.

---

## 3. Signing

The project ships with a release keystore so that every build you make can be
installed as an update over the previous one:

```
android/app/spendly-release.jks     keystore (alias: spendly)
android/key.properties              passwords + alias used by Gradle
```

`android/app/build.gradle.kts` reads `android/key.properties`; if the file is
missing it falls back to debug signing.

**Treat `key.properties` and the `.jks` as private.** Anyone with them can build
an APK that Android will accept as an update to your installed SPENDLY. To use
your own key instead:

```bash
keytool -genkeypair -v -keystore android/app/spendly-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 -alias spendly
```

then edit `android/key.properties` with your passwords. (Changing the key later
means uninstalling the app before installing the new build.)

---

## 4. Project layout

```
lib/
  main.dart                     bootstrap: services, database, providers
  app.dart                      MaterialApp + lock gate
  core/
    constants.dart              design tokens, default categories, icon palette
    theme.dart                  AMOLED + gold Material 3 theme
    formatters.dart             Money (integer paise) and Dates helpers
  data/
    database/app_database.dart  SQLite schema, seeding, wipe
    models/models.dart          Transaction, Category, Budget, SavingsGoal
    repositories/repositories.dart  all SQL, encryption on read/write
    services/
      encryption_service.dart   AES-256-CBC field encryption + key in Keystore
      auth_service.dart         PIN hashing (SHA-256, 20k rounds) + biometrics
      csv_service.dart          RFC-4180 parser + statement import heuristics
      backup_service.dart       encrypted backup / restore / CSV export
      pdf_service.dart          PDF report builder (pdf package)
      notification_service.dart local budget notifications
  domain/
    analytics.dart              pure money maths used by every screen
    insight_engine.dart         the rule-based insight rules
  state/                        ChangeNotifier stores (app state + data)
  ui/
    screens/                    13 screens
    widgets/                    shared cards, charts (CustomPainter), tiles
test/                           46 tests: money, analytics, CSV, insights, widgets
```

Money is stored as **integer minor units (paise)** everywhere — never as a
double — so totals cannot drift.

---

## 5. Implemented features (against the brief)

**1 Platform & technology** — Android, Flutter/Dart, null-safe, min SDK 26,
app name SPENDLY, package `com.spendly.personal`, ₹ currency, local storage,
no internet needed for any feature.

**2 Design & UI** — pure black background, antique gold accents, Noto Sans
typography, rounded cards, animated charts and progress bars, minimal icons,
portrait-responsive layouts, dark theme only.

**3 Dashboard** — total balance (all time), total income, total expenses,
monthly spending, remaining budget, recent transactions, monthly expense chart
(daily bars + category donut), highest spending category, savings overview with
a six-month net trend, and a month selector (previous months, current month).

**4 Income & expense management** — add, edit, delete (swipe or button), notes,
categories, dates, search, and filters by type, category and date range. Nine
default expense categories plus six income categories, and custom categories
with your own name, icon and colour.

**5 AI spending insights** — highest spending category, month-over-month
comparison, unusual category increases against a three-month average, spending
patterns (heaviest weekday, average day, largest single expense), budget
status, savings rate, a practical suggestion, and a one-line monthly summary.
The screen states plainly that these are **rule-based calculations, not a
trained AI model**, and nothing is sent anywhere.

**6 Budget & savings** — overall monthly budget, per-category budgets,
progress indicators, in-app warnings and (optional) system notifications when a
budget passes 85% or is exceeded, savings goals with add/withdraw and progress.

**7 Payment & bank import** — no unofficial APIs, no scraping, no accessibility
tricks, no PIN/OTP/password prompts. Import is: pick a CSV you already exported
(Google Pay / PhonePe / Paytm / bank), SPENDLY detects the columns (date,
narration, amount, debit, credit, type), suggests a category from the
description, shows every row for review with a per-row expense/income toggle,
and saves only what you confirm.

**8 Privacy & security** — no accounts, no social/family features, no ads, no
analytics, no cloud sync, no server. Data lives in the app's private SQLite
file. Transaction notes and goal names are encrypted with AES-256-CBC using a
key generated on the device and held in Android's Keystore through
`flutter_secure_storage`. Optional PIN lock (4–6 digits, salted SHA-256 with
20,000 rounds) and optional biometric unlock. Local backup/restore with a
passphrase-encrypted file. "Clear all data" with a double confirmation.

**9 Reports** — daily, weekly, monthly and yearly reports with income/expense/
net/savings rate, category breakdown, income-vs-expense chart, savings report,
and CSV **and** PDF export (both go through the Android share sheet).

**10 Settings** — currency, default monthly budget, app lock, backup/restore,
export CSV, import CSV, categories, notifications, clear all data, About.

**11 Code quality** — UI / state / data separation, `flutter analyze` clean
(no errors, no warnings), errors surfaced in the UI instead of being swallowed,
loading/empty/error states on every data screen, no placeholder buttons, 46
tests covering money maths, analytics, CSV import and the insight rules.

---

## 6. Not implemented, or deliberately different

Be aware of these before you rely on the app:

1. **No direct Google Pay / PhonePe / Paytm / bank integration.** None of them
   offers a personal-use API for reading your history, so anything claiming to
   would be scraping. Import is CSV-only, by design, and the app never asks for
   a UPI PIN, OTP, card PIN or bank password.
2. **Insights are rule-based, not a machine-learning model.** They are useful
   and honest, but they are thresholds and averages over your own data.
3. **The SQLite file itself is not SQLCipher-encrypted.** Sensitive free text
   (notes, goal names) is encrypted field-by-field, and backups are fully
   encrypted, but amounts, dates and category ids are plain integers in the app's
   private database so SQL can total them. Full-file encryption would need
   SQLCipher; that is the next hardening step if you want it.
4. **App lock asks for the PIN when SPENDLY starts**, not every time it returns
   from the background (that would fire on every file picker and share sheet).
   Use the lock icon on the dashboard to lock immediately.
5. **No recurring/standing transactions and no multi-currency conversion.**
   The currency setting changes the displayed symbol only.
6. **Budget notifications are best-effort.** They are posted when you save a
   transaction, and only if Android has granted notification permission; the
   in-app warning always appears regardless.
7. **The APK was not built inside the environment that produced this ZIP.**
   That environment could not reach the Gradle plugin repository and had too
   little RAM for an Android build, so the APK could not be produced there.
   Everything else was checked: `flutter analyze` is clean and all 46 tests
   pass. Build the APK with section 1 or section 2 above.

---

## 7. Data model

| table | purpose |
| --- | --- |
| `transactions` | type, amount (paise), category, encrypted note, date, payment method, source (manual/csv) |
| `categories` | name, type, icon code point, colour, default flag |
| `budgets` | month key (`2026-11`), optional category id (null = overall), amount |
| `goals` | encrypted name, target, saved, target date, encrypted note |
| `settings` | key/value pairs (currency, default budget, lock flags, notifications) |

Backups are a single `.spbak` text file: a header line, a salt, an IV and the
AES-256-CBC ciphertext of a JSON document. The key is derived from your
passphrase with 100,000 SHA-256 rounds, so a backup can be restored on a new
phone — and is useless without the passphrase.

---

## 8. Verified in this build

- `flutter analyze` → **no errors, no warnings** (only `material.dart` deprecation
  notices from Flutter 3.50's move to `package:material_ui`, which is left as-is
  for compatibility with older Flutter versions).
- `flutter test` → **46/46 passing**.
- `flutter build bundle --release` → succeeds, bundling the four Noto Sans
  weights and the Material icon font.

## 9. Not verified here

- The Gradle/Android assembly itself (blocked, see 6.7). Expect to run
  `flutter build apk --release` once on your machine or in CI.
- Runtime behaviour on a real device: no emulator or phone is available in this
  environment. First things to try after installing: add one expense, set a
  monthly budget, create a savings goal, import a CSV, export a PDF report,
  enable the PIN lock, and take a backup.

## 10. Fonts and licences

Noto Sans (SIL Open Font License 1.1) is bundled in `assets/fonts/` for the UI
and the PDF reports so the ₹ glyph renders everywhere. Flutter's Material Icons
font is used for category icons.
