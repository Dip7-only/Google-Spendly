# SPENDLY 3.0 — Release & Architecture Guide

## Overview
**SPENDLY 3.0** (`versionCode = 3`, `versionName = "3.0.0"`) upgrades the existing SPENDLY personal & family finance Android application into a complete offline-first financial ecosystem while preserving the official SPENDLY brand identity, adaptive launcher icon, encrypted Room database, and Spendly AI assistant.

## Key SPENDLY 3.0 Capabilities
- **Multi-Wallet & Account Management**: Bank, Cash, UPI, Card, and Digital Wallet accounts with opening balances, live computed balances, low-balance alerts, and account-to-account transfers with optional fees.
- **Play-Policy Compliant Automatic Expense Tracking**: Opt-in `NotificationListenerService` for payment/bank alerts plus an on-device Paste SMS/UPI alert parser, duplicate fingerprinting, confirmation inbox, and strict OTP / UPI PIN / MPIN / CVV / password blocking. No `READ_SMS` or `RECEIVE_SMS` permissions are requested.
- **AI Receipt Scanner**: Zero-permission Android Photo Picker (`PickVisualMedia`) paired with Firebase AI Logic (`gemini-3.8-flash`) multimodal JSON extraction to pre-fill amount, merchant, items, date, payment method, and category.
- **Budgets & Savings**: 50% / 80% / 100% milestone alerts, No-Spending Day Tracker (monthly count, current streak, best streak), 6-Month Budget History, and Savings Goals + Emergency Fund tracker.
- **EMI & Loan Manager**: Reducing-balance EMI calculator, scheduled payment logging, early prepayments, principal/interest breakdown, and completion tracking.
- **Subscriptions & Recurring Bills**: Weekly/Monthly/Quarterly/Yearly cycles, renewal/due reminders, and 1-tap Pay & Log Expense.
- **Expense Calendar**: Interactive monthly calendar with daily income/expense badges, scheduled EMI/bill/subscription/debt indicators, and date-anchored "+ Add Entry".
- **Advanced Wealth Tools**: Net Worth Tracker (assets vs liabilities), 0–100 Financial Health Score, Lending & Borrowing ledger with settlements, and Split Expense Calculator that saves your share and creates receivable debt entries.
- **Reports & Multi-Format Exports**: Daily/Weekly/Monthly/Yearly analytics, Wallet/EMI/Subscription summary cards, PDF report, CSV export, and multi-sheet Excel (`.xls` SpreadsheetML) export.
- **Security, Privacy & Backup**: Android Keystore AES-256-GCM note encryption, salted PBKDF2 PIN lock with 5-attempt 30s brute-force lockout, Biometric unlock, Auto-Lock on Background (`ON_STOP`), Privacy Screen (`FLAG_SECURE`), encrypted v3 backup/restore, and automatic local snapshots.
- **Bilingual UI & Widget**: English & বাংলা UI (`LocalSpendlyStrings`), `BDT (৳)` + `INR (₹)` + global currencies, and an interactive Home Screen Summary Widget (`SpendlySummaryWidgetProvider`).

## Building & Installing the APK
- **Debug APK**: Run `gradle :app:assembleDebug` to generate `app/build/outputs/apk/debug/app-debug.apk`.
- **Unit & Robolectric Tests**: Run `gradle :app:testDebugUnitTest`.

## Production Release Notes (Google Play)
1. **Release Signing**: Before uploading an AAB/APK to Google Play, configure your private production release keystore (never commit production keystores to source control) or enroll in Play App Signing.
2. **Firebase App Check (Play Integrity)**: Debug builds use `DebugAppCheckProviderFactory`; release builds automatically initialize `PlayIntegrityAppCheckProviderFactory`. Register your Play App Signing SHA-256 fingerprint in Firebase Console → App Check before publishing.
3. **Play Policy Verification**:
   - No `READ_SMS`, `RECEIVE_SMS`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions are declared.
   - Media selection uses the zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`).
   - Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`) is strictly opt-in via Android system settings and only inspects user-approved payment/bank alerts while dropping OTP/PIN messages immediately in memory.
