# SPENDLY 4.0.0 — Production Release Security Audit Report

**Project Type:** Native Android Application (Kotlin, Jetpack Compose, Room SQLite v5, Supabase Auth/PostgREST, Firebase AI Logic)  
**Application ID:** `com.aistudio.spendly.kpxmvr`  
**Version Audited:** `4.0.0` (`versionCode = 4`)

---

## Security Summary

**Reviewed Files:** Complete Android source tree (`app/src/main/**`), Gradle build & ProGuard configs (`app/build.gradle.kts`, `app/proguard-rules.pro`), Android manifest & network config (`AndroidManifest.xml`, `network_security_config.xml`), Supabase SQL migration (`supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql`), GitHub workflows (`.github/workflows/*.yml`), and repository ignore rules (`.gitignore`, `.env.example`).  
**Issues Resolved in This Audit:** 1

### Issues Resolved

| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Signing Key & Secret Exposure on GitHub | `.gitignore` | 1–19 | `.gitignore` excluded `debug.keystore` and `.env`, but did not ignore release keystores (`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `*.key`), signing property files (`keystore.properties`, `signing.properties`), variant env files (`.env.*`), or built binaries (`*.apk`, `*.aab`, `*.zip`). | High | Fixed | Updated `.gitignore` to block all private keystore extensions, signing property files, `.env.*` (preserving `!.env.example`), and compiled APK/AAB/ZIP artifacts from being committed to GitHub. |

### Safeguards Verified

| Area | File(s) | How It's Protected |
|---|---|---|
| **No Hardcoded Secrets or Signing Passwords** | `app/build.gradle.kts`, `.env.example`, `SupabaseConfig.kt`, `.github/workflows/release-android.yml` | Release keystore path and passwords are read exclusively from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or GitHub Actions Secrets, then shredded after CI builds. Zero OAuth client secrets or Supabase `service_role` keys exist in the project. |
| **Mandatory 6-Digit PIN & Brute-Force Protection** | `BackupCrypto.kt`, `KeystoreCrypto.kt`, `SettingsDataStore.kt`, `SpendlyAuthSyncViewModel.kt` | PINs are hashed with salted PBKDF2-HMAC-SHA256 (120,000 iterations), wrapped with Android Keystore AES-256-GCM, verified in constant time (`MessageDigest.isEqual`), and protected by persistent exponential lockout. |
| **Strict Fingerprint-Only Biometric Unlock** | `FingerprintAuthManager.kt`, `KeystoreCrypto.kt`, `LockScreen.kt` | Requires hardware `PackageManager.FEATURE_FINGERPRINT` + `BIOMETRIC_STRONG` + a Keystore `CryptoObject` with `setInvalidatedByBiometricEnrollment(true)`. Face Unlock is strictly excluded everywhere. |
| **Transport & Release Build Hardening** | `AndroidManifest.xml`, `network_security_config.xml`, `app/build.gradle.kts`, `AppCheckHelper.kt` | `cleartextTrafficPermitted="false"` enforces HTTPS-only network traffic; release builds enforce `isDebuggable = false`; `AppCheckHelper.kt` switches automatically from `DebugAppCheckProviderFactory` (debug only) to `RecaptchaAppCheckProviderFactory` in release builds. |
| **Privacy Screen & Local Vault Isolation** | `MainActivity.kt`, `SpendlyRepository.kt`, `SpendlyDatabase.kt` | `FLAG_SECURE` hides balances in Recent Apps and blocks screenshots by default; `android:allowBackup="false"` blocks unencrypted OS cloud backup extraction; switching Google accounts isolates local vaults using Keystore-encrypted snapshots. |
| **Least-Privilege Permissions (Play Protect)** | `AndroidManifest.xml`, `PermissionAuditor.kt` | Declares zero `READ_SMS`, `RECEIVE_SMS`, `CAMERA`, `READ_EXTERNAL_STORAGE`, or Face permissions. Receipt photos use the zero-permission Android Photo Picker (`PickVisualMedia`). |
| **Database & Cloud Access Control** | `supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql`, `SpendlyDatabase.kt` | All 12 Supabase PostgreSQL tables enable Row Level Security enforcing `auth.uid() = user_id` across `SELECT`/`INSERT`/`UPDATE`/`DELETE`, and `delete_my_account()` validates `auth.uid()` before purging user data. All local Room DAOs use parameterized queries. |

---

## Pre-Release Security Checklist (Before Uploading to Play Store)

1. Generate your release keystore (`my-upload-key.jks`, alias `upload`) locally and store an encrypted offline backup — never commit it to GitHub.
2. Confirm `git status` shows zero `.env`, `.jks`, `.keystore`, or `.pem` files before pushing.
3. Add `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` as **GitHub Actions Secrets** (and optionally `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `GOOGLE_WEB_CLIENT_ID`).
4. Register your release upload certificate SHA-1 / SHA-256 fingerprints in Google Cloud Console (Android OAuth Client) and Google Play Console (Play App Signing).
5. Verify your Supabase SQL migration has been applied with Row Level Security active on all 12 tables.
