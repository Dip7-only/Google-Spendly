# SPENDLY 4.0 — Master Upgrade & Delivery Report

**Application Name:** SPENDLY  
**Package / Application ID:** `com.aistudio.spendly.kpxmvr` (Namespace: `com.example`)  
**Version:** `4.0.0` (`versionCode = 4`, upgraded from `3.0.0` / `versionCode = 3`)  
**Platform:** Native Android (Kotlin, Jetpack Compose, Material 3, Room v5, Supabase Auth & PostgREST, Firebase AI Logic)

---

## 1. Complete Project Audit (SPENDLY 3.0 -> 4.0)

Before upgrading, the full SPENDLY 3.0 codebase was audited:

| Area | SPENDLY 3.0 State | SPENDLY 4.0 Upgrade |
|---|---|---|
| **Branding & UI** | Official Spendly logo, adaptive icon, Midnight Black (`#050B12`) / Emerald (`#00D68F`) / Mint (`#63F58A`) dark & light themes | 100% preserved and extended cleanly across all new onboarding, profile, sync, backup, and security screens |
| **Authentication** | Offline local profiles only (no cloud user auth) | Real **Google OAuth + Supabase Auth** via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` + SHA-256 nonce) with PKCE browser deep-link fallback (`com.aistudio.spendly.kpxmvr://auth-callback`), encrypted session persistence, token refresh, isolated local vaults per account, logout, and permanent `delete_my_account()` RPC |
| **Permissions** | Runtime `POST_NOTIFICATIONS` inside Settings; zero SMS/Storage/Camera permissions | Added **First-Launch Permission Setup Wizard** & **Settings Permission Manager** with live Android status checks (`Granted`, `Denied`, `Denied (Open Settings)`, `Unavailable`, `Auto-Granted`), direct Settings shortcuts, and zero fake popups for `INTERNET` |
| **App PIN** | Optional 4–6 digit PIN (20,000 PBKDF2 iterations) | **Mandatory 6-Digit PIN** (PBKDF2-HMAC-SHA256 **120,000 iterations** + Android Keystore AES-256-GCM wrapping + persistent brute-force lockout + Change PIN + Google re-auth Forgot PIN recovery). Backward-compatible verification preserved for upgrading SPENDLY 3.0 PINs |
| **Biometric Unlock** | `BIOMETRIC_STRONG or BIOMETRIC_WEAK` (permitted Face Unlock) | **Strict Fingerprint-Only `BiometricPrompt`** (`BIOMETRIC_STRONG` + `PackageManager.FEATURE_FINGERPRINT` + hardware Keystore `CryptoObject` with `setInvalidatedByBiometricEnrollment(true)`). Face Unlock is strictly excluded everywhere |
| **Auto-Lock & Privacy** | Background lock (immediate only) + `FLAG_SECURE` default off | Configurable **Auto-Lock Timeout** (`Immediately`, `30 seconds`, `1 minute`, `5 minutes`) + `FLAG_SECURE` enabled by default |
| **Local Database** | Room v4 (12 tables) | Non-destructive **Room v5** (`MIGRATION_4_5`) adding `sync_records`, `sync_conflicts`, `cloud_backup_logs`, and `account_vaults` |
| **Cloud Sync & Backup** | Local encrypted `.spendly` files only | Real two-way **SupabaseSyncEngine** + `CloudSyncWorker` WorkManager + reactive `ConnectivityManager` sync, stable UUIDs, soft-delete tombstones, optimistic conflict detection (`SyncConflictPolicy`), and verified SHA-256 encrypted cloud backups |
| **AI & Core Finance** | Multi-wallets, EMIs, subscriptions, recurring bills, budgets, goals, calendar, PDF/Excel/CSV, Spendly AI + Monthly Recap | 100% preserved; CRUD mutations now automatically mark dirty sync records and schedule cloud sync |

---

## 2. Updated `AndroidManifest.xml` & Network Security Configuration

- **`/app/src/main/res/xml/network_security_config.xml`**: Enforces `cleartextTrafficPermitted="false"` globally (HTTPS-only).
- **`/app/src/main/AndroidManifest.xml`**:
  - `android:networkSecurityConfig="@xml/network_security_config"`
  - `android:usesCleartextTraffic="false"`
  - `android:launchMode="singleTop"` on `MainActivity` with PKCE OAuth redirect intent filter:
    - Scheme: `com.aistudio.spendly.kpxmvr`
    - Host: `auth-callback`
  - `<uses-feature android:name="android.hardware.fingerprint" android:required="false" />`
  - **Declared Permissions (Least-Privilege):**
    - `android.permission.INTERNET` (install-time normal permission)
    - `android.permission.ACCESS_NETWORK_STATE` (install-time normal permission)
    - `android.permission.POST_NOTIFICATIONS` (runtime permission on Android 13+)
    - `android.permission.USE_BIOMETRIC` (hardware-backed fingerprint prompt)
    - Optional user-enabled `BIND_NOTIFICATION_LISTENER_SERVICE` for opt-in payment alert auto-tracking
  - **Zero Restricted Permissions:** No `READ_SMS`, `RECEIVE_SMS`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `CAMERA`, or Face recognition permissions.

---

## 3. Room v5 Local Database Schema (`MIGRATION_4_5`)

All existing SPENDLY 3.0 tables and financial records are preserved non-destructively via `MIGRATION_4_5` (`SpendlyDatabase.kt`):
1. `sync_records` — tracks `(ownerUserId, entityType, localId)` -> stable `syncUuid`, `localVersion`, `lastSyncedVersion`, `updatedAtMillis`, `dirty`, `deleted`, `tombstoneAtMillis`.
2. `sync_conflicts` — stores unmerged simultaneous local/cloud modifications (`localSummary`, `cloudSummary`, `localJson`, `cloudJson`) for explicit user resolution ("Keep Local" / "Keep Cloud").
3. `cloud_backup_logs` — records cloud backup history (`backupId`, `ownerUserId`, `createdAtMillis`, `recordCount`, `isAutomatic`, `status`, `payloadSha256`).
4. `account_vaults` — stores AES-256-GCM Keystore-encrypted local account snapshots so switching Google accounts or signing out never leaks financial data across accounts.

---

## 4. Supabase PostgreSQL Schema & Row Level Security (RLS)

Complete idempotent SQL migration file:  
`/supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql`

### 12 Cloud Tables (All Protected by Strict RLS `auth.uid() = user_id`)
1. `public.profiles`
2. `public.wallets`
3. `public.categories`
4. `public.transactions`
5. `public.budgets`
6. `public.savings_goals`
7. `public.emi_records`
8. `public.subscriptions`
9. `public.recurring_transactions`
10. `public.user_settings`
11. `public.sync_metadata`
12. `public.cloud_backups`

### Security & Deletion RPC
- Every table executes `ALTER TABLE ... ENABLE ROW LEVEL SECURITY;` with explicit `SELECT`, `INSERT`, `UPDATE`, and `DELETE` policies enforcing `auth.uid() = user_id` (and `auth.uid() = id` on `profiles`).
- `public.delete_my_account()` (`SECURITY DEFINER`) verifies `auth.uid() IS NOT NULL`, purges all user-owned rows across all 12 tables, and deletes the user from `auth.users`.
- No Supabase `service_role` key or Google OAuth client secret is stored anywhere in the Android app.

---

## 5. Google OAuth, Supabase & Secrets Setup Guide

Because real cloud authentication and sync require your own Supabase project and Google Cloud OAuth credentials, perform these one-time setup steps:

### Step A — Run the Supabase SQL Migration
1. Open your Supabase project -> **SQL Editor**.
2. Paste and run `/supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql`.

### Step B — Configure Google Cloud OAuth & SHA Fingerprints
1. In **Google Cloud Console -> APIs & Services -> Credentials**:
   - Create a **Web Application** OAuth 2.0 Client ID (used by both Supabase Auth and Jetpack `CredentialManager` `GOOGLE_WEB_CLIENT_ID`).
   - Create an **Android** OAuth 2.0 Client ID with:
     - Package name: `com.aistudio.spendly.kpxmvr`
     - SHA-1 and SHA-256 fingerprints from your debug keystore and your Google Play App Signing / release upload keystore.
2. In **Supabase Dashboard -> Authentication -> Providers -> Google**:
   - Enable Google provider.
   - Enter the Google **Web Client ID** and **Web Client Secret** (server-side in Supabase ONLY — never in the Android APK).
   - Under **Authentication -> URL Configuration -> Redirect URLs**, add:
     - `com.aistudio.spendly.kpxmvr://auth-callback`

### Step C — Add Public Keys in AI Studio Secrets Panel
Add these 3 values in the **AI Studio Secrets panel** (declared in `/.env.example`, injected into `BuildConfig` at build time):
- `SUPABASE_URL` = `https://<your-project-ref>.supabase.co`
- `SUPABASE_ANON_KEY` = `<your-supabase-anon-public-key>`
- `GOOGLE_WEB_CLIENT_ID` = `<your-web-client-id>.apps.googleusercontent.com`

*(Until those 3 secrets are provided, SPENDLY 4.0 gracefully runs in full-featured **Local Offline Mode** and clearly shows configuration status on the Login & Sync screens without crashing or faking sync.)*

---

## 6. Real Android Permission Audit & SMS Investigation

### Managed Permissions in Onboarding Wizard & Settings Permission Manager
| Permission | Type | Live Statuses Shown | Behavior |
|---|---|---|---|
| **Notifications (`POST_NOTIFICATIONS`)** | Runtime (Android 13+) | `Granted`, `Denied`, `Denied (Open Settings)`, `Auto-Granted` (Android <=12) | Real `ActivityResultContracts.RequestPermission()`; opens App Settings if permanently denied |
| **Internet & Network State** | Install-time Normal | `Auto-Granted` | Never triggers a fake runtime dialog; explains HTTPS cloud sync usage |
| **Payment Alert Auto-Track** | Special System Access | `Granted` / `Denied` | Optional `NotificationListenerService`; opens Android Notification Access settings directly |
| **Fingerprint Sensor** | Hardware Capability | `Granted` (Ready) / `Unavailable` / `Denied` (Not Enrolled) | Checks `PackageManager.FEATURE_FINGERPRINT` + `BiometricManager.BIOMETRIC_STRONG` |

### SMS Permission Investigation & Play Protect Verdict
- **Finding:** SPENDLY 4.0 declares **zero** SMS permissions (`READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`).
- **Why this protects users & prevents Play Protect warnings:** Google Play strictly restricts SMS permissions to default SMS handlers and flags financial apps requesting `READ_SMS`/`RECEIVE_SMS` during Play Protect and Play Console review.
- **Compliant Alternative Used:** SPENDLY provides opt-in payment notification parsing (`NotificationListenerService`) plus manual SMS/statement paste & CSV import, and automatically filters out OTPs, PINs, CVVs, and banking credentials.

---

## 7. Play Protect & Mobile Security Audit

- **Mandatory 6-Digit PIN:** Enforced during first-launch onboarding and on app launch. Hashed with PBKDF2-HMAC-SHA256 (120,000 iterations, random 128-bit salt), wrapped via Android Keystore AES-256-GCM, verified in constant time (`MessageDigest.isEqual`), with persistent exponential lockout (30s at 5 attempts, 120s at 8 attempts, 300s at 10+ attempts).
- **Strict Fingerprint-Only Biometrics:** Enforces `FEATURE_FINGERPRINT` + `BIOMETRIC_STRONG` + Keystore `CryptoObject` (`setUserAuthenticationRequired(true)`, `setInvalidatedByBiometricEnrollment(true)`). Face Unlock is excluded in code and UI. Enrollment changes automatically invalidate the Keystore key and require 6-digit PIN verification.
- **Auto-Lock & Recent Apps Protection:** Lifecycle-tracked background timeout (`Immediately`, `30 seconds`, `1 minute`, `5 minutes`) + `WindowManager.LayoutParams.FLAG_SECURE` enabled by default.
- **Transport & Build Hardening:** `cleartextTrafficPermitted="false"`, `isDebuggable = false` in release, `isMinifyEnabled = true` / `isShrinkResources = true` in release, zero hardcoded secrets, zero ad SDKs, zero dynamic code loading.
- **Release Signing Readiness:** To eliminate "Unknown developer / Play Protect unverified" warnings on physical phones, build a release AAB/APK signed with your private upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and distribute via Google Play Internal/Production tracks.

---

## 8. Implemented Automatically vs Manual Configuration Checklist

### Implemented & Verified in Codebase
- [x] Room v5 database (`MIGRATION_4_5`) preserving all SPENDLY 3.0 tables & records
- [x] Supabase Auth HTTPS client (`CredentialManager` Google Sign-In + PKCE deep-link fallback + refresh + profile upsert + `delete_my_account` RPC)
- [x] Keystore-encrypted session storage (`SecureSessionStore`) & isolated per-account local vaults (`AccountVaultEntity`)
- [x] Bidirectional `SupabaseSyncEngine` + `SyncConflictPolicy` + `CloudSyncWorker` + reactive connectivity sync
- [x] Verified SHA-256 encrypted Cloud Backup & Restore + failure notification (`BudgetAlertNotifier.notifyBackupFailure`)
- [x] First-Launch Welcome, Permission Setup Wizard, Google Login, Mandatory 6-Digit PIN Creation/Confirm, Fingerprint-Only Setup
- [x] Upgraded 6-Digit PIN + Fingerprint-Only `LockScreen` with Forgot PIN Google recovery & persistent lockout countdown
- [x] Account Profile screen (Coil avatar, verified email, sync, change PIN, fingerprint toggle, switch account, logout, permanent delete)
- [x] Cloud Sync Status & Conflict Resolution screen, Cloud & Local Backup Center screen, Security Settings & Play Protect Audit screen, Permission Manager screen
- [x] `network_security_config.xml`, Manifest hardening, `versionCode = 4`, `versionName = "4.0.0"`
- [x] Complete SQL migration + strict RLS policies (`/supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql`)
- [x] JVM Unit Tests (`Spendly40SecurityAndSyncTest.kt` + all prior SPENDLY 1.0–3.0 domain/AI/recap tests)

### Requires Your External Project Configuration
- [ ] Run `/supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql` in your Supabase SQL Editor
- [ ] Configure Google OAuth Android & Web Client IDs (with SHA-1/SHA-256) in Google Cloud Console & Supabase Auth
- [ ] Add `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `GOOGLE_WEB_CLIENT_ID` in the AI Studio **Secrets panel**
- [ ] Supply your release signing keystore when generating a signed Play Store release AAB/APK
