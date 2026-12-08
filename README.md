# SPENDLY 4.0 — Personal & Family Finance Ecosystem (Native Android)

**SPENDLY** is a native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room SQLite (v5)**, **Supabase Auth & PostgREST**, **Firebase AI Logic (App Check)**, **WorkManager**, and **Android Keystore** hardware encryption.

| Property | Value |
|---|---|
| **Platform** | Native Android (Kotlin / Jetpack Compose) |
| **Application ID (Package Name)** | `com.aistudio.spendly.kpxmvr` *(NEVER change across future releases)* |
| **Namespace** | `com.example` |
| **Current Version** | `5.1.0` (`versionCode = 8`) |
| **Min / Target / Compile SDK** | `26` / `36` / `36.1` |
| **Gradle / Java Toolchain** | Gradle `9.3.1`, JDK `17` |

---

## Key Features (SPENDLY 4.0.0)

- **Complete Personal & Family Finance:** Multi-wallets & transfers, EMI/loan tracking, subscriptions & recurring bills, expense calendar, net worth & wealth tools, budgets & savings goals, family member profiles, PDF/Excel/CSV reports, and home screen widget.
- **Spendly AI & Monthly Recap:** Powered by Firebase AI Logic with App Check attestation (bilingual English / বাংলা chat, smart natural-language entry, receipt scanning via zero-permission Android Photo Picker, and AI Monthly Recap reports).
- **Real Google OAuth + Supabase Cloud Sync:** Sign in with Google via Jetpack `CredentialManager` (with PKCE browser fallback), two-way Room + Supabase PostgreSQL synchronization, strict Row Level Security (`auth.uid() = user_id`), optimistic conflict resolution, isolated per-account local vaults, and verified SHA-256 encrypted cloud backups.
- **Hardened Mobile Security:** Mandatory 6-digit PIN (salted PBKDF2-HMAC-SHA256, 120,000 iterations, Android Keystore AES-256-GCM wrapped + persistent brute-force lockout), strict Fingerprint-only `BiometricPrompt` (`BIOMETRIC_STRONG` + `FEATURE_FINGERPRINT`; Face Unlock excluded), configurable Auto-Lock Timeout (`Immediately`, `30s`, `1m`, `5m`), `FLAG_SECURE` privacy screen, HTTPS-only network policy, and zero SMS/broad-storage/camera permissions.

---

## 1. Exporting the Complete Project & Uploading to GitHub

### Export from Google AI Studio
1. Open the **Settings / Export** menu in Google AI Studio.
2. Select **Download ZIP** (for a full local archive of the native Android project) or **Push to GitHub** directly.

### Upload to GitHub via Git CLI
> **Important:** Verify that `.env`, `*.jks`, `*.keystore`, and `local.properties` are never staged — `.gitignore` is pre-configured to exclude them automatically.

```bash
git init
git add .
git status   # Confirm NO .env, .jks, .keystore, or private keys appear
git commit -m "Release SPENDLY 4.0.0 production-ready Android project"
git branch -M main
git remote add origin https://github.com/<your-username>/spendly-android.git
git push -u origin main
```

---

## 2. Local Build Instructions (Android Studio or CLI)

### Prerequisites
- **JDK 17** (Temurin / OpenJDK 17)
- **Android SDK 36** (Android Studio Meerkat or newer)
- **Gradle 9.3.1** (or Android Studio's synced Gradle distribution)

### Configure Public Client Identifiers (Optional for Local Offline Mode)
Copy `.env.example` to `.env` (never commit `.env`) and fill in your Supabase & Google OAuth Web Client values:
```properties
SUPABASE_URL=https://<your-project-ref>.supabase.co
SUPABASE_ANON_KEY=<your-supabase-anon-key>
GOOGLE_WEB_CLIENT_ID=<your-web-client-id>.apps.googleusercontent.com
```
*(Run `/supabase/migrations/20261129_spendly_4_0_schema_and_rls.sql` in your Supabase SQL Editor first.)*

### Run Unit Tests & Build Debug APK
```bash
gradle :app:testDebugUnitTest \
  --tests "com.example.Spendly40SecurityAndSyncTest" \
  --tests "com.example.Spendly30DomainTest" \
  --tests "com.example.SpendlyDomainTest" \
  --tests "com.example.SpendlyAiDomainTest" \
  --tests "com.example.SpendlyMonthlyRecapTest" \
  --tests "com.example.ExampleUnitTest"

gradle :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

---

## 3. Production Release Signing (APK & Play Store AAB)

### Step A — Create Your Private Upload Keystore (Once Only!)
Generate your permanent release keystore **locally on a secure machine** and back it up in a password manager / encrypted offline vault. **Never commit this file to GitHub.**

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```
> Keep the alias as `upload` to match `app/build.gradle.kts` (`keyAlias = "upload"`).

Record your release SHA-1 and SHA-256 fingerprints for Google Cloud OAuth & Play Console:
```bash
keytool -list -v -keystore my-upload-key.jks -alias upload
```

### Step B — Build Signed Release APK & AAB Locally
```bash
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="your-keystore-password"
export KEY_PASSWORD="your-key-password"

# Signed Production APK (sideload / direct install / GitHub Releases)
gradle :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk

# Signed Android App Bundle (Google Play Store)
gradle :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab
```

### Step C — Automated Signed Releases via GitHub Actions
This repository includes two workflows:
- **`.github/workflows/build-apk.yml`**: Runs unit tests and builds a debug APK on every push/PR to `main`.
- **`.github/workflows/release-android.yml`**: Builds **both** signed `app-release.apk` and Play Store `app-release.aab` with SHA-256 checksums and attaches them to a GitHub Release.

To enable automated signed releases:
1. Base64-encode your private upload keystore locally:
   ```bash
   base64 -w 0 my-upload-key.jks > keystore.b64
   ```
2. Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `KEYSTORE_BASE64`: Contents of `keystore.b64` *(delete `keystore.b64` locally afterward)*
   - `STORE_PASSWORD`: Your keystore password
   - `KEY_PASSWORD`: Your key password
   - `SUPABASE_URL`: Your Supabase project URL *(optional)*
   - `SUPABASE_ANON_KEY`: Your Supabase anon key *(optional)*
   - `GOOGLE_WEB_CLIENT_ID`: Your Google OAuth Web Client ID *(optional)*
3. Tag and push a release:
   ```bash
   git tag v4.0.0
   git push origin v4.0.0
   ```
4. Open **GitHub → Releases** (or **Actions → Release SPENDLY**) to download `app-release.apk`, `app-release.aab`, and `SHA256SUMS.txt`.

---

## 4. Releasing Future Updates (SPENDLY 4.1, 4.2, and 5.0)

To guarantee that every future version updates existing installations seamlessly **without losing user data**:

### Golden Rules (NEVER Break These)
1. **NEVER change `applicationId`:** Keep `applicationId = "com.aistudio.spendly.kpxmvr"` in `app/build.gradle.kts` forever. Changing it causes Android & Google Play to treat the update as a brand-new app.
2. **NEVER lose or replace your upload keystore:** Always sign 4.0, 4.1, 4.2, and 5.0 with the exact same `my-upload-key.jks` (`upload` alias). Android refuses to install an update signed with a different certificate.
3. **ALWAYS increment `versionCode` monotonically:** Every release must have a strictly higher integer `versionCode`:
   - `4.0.0` → `versionCode = 4`
   - `4.1.0` → `versionCode = 5`
   - `4.2.0` → `versionCode = 6`
   - `5.0.0` → `versionCode = 7`
4. **ALWAYS write non-destructive Room & Supabase migrations:**
   - **Never** add `.fallbackToDestructiveMigration()` to `SpendlyDatabase.kt`.
   - Whenever you add a table or column in Room (currently `version = 5`), bump `@Database(..., version = 6)` and register `MIGRATION_5_6` in `addMigrations(...)` using `ALTER TABLE` / `CREATE TABLE IF NOT EXISTS`.
   - Keep Supabase SQL changes additive (`ADD COLUMN IF NOT EXISTS`, `CREATE TABLE IF NOT EXISTS`) with RLS enabled on every new table.
   - Never drop backward compatibility for legacy backup formats or PBKDF2 PIN hash verification (`BackupCrypto.verifyPin`).

### Step-by-Step Release Flow (Example: SPENDLY 4.1.0)
1. Develop and test your new features on a feature branch (e.g., `feature/spendly-4.1`).
2. If you changed Room entities, increment Room `version` (e.g., `5 -> 6`) and add `MIGRATION_5_6` in `SpendlyDatabase.kt`.
3. Update `app/build.gradle.kts`:
   ```kotlin
   versionCode = 5
   versionName = "4.1.0"
   ```
4. Update the About version string in `SettingsScreen.kt` / `SettingsDialogs.kt`.
5. Run all unit tests (`gradle :app:testDebugUnitTest ...`) and verify clean compilation.
6. Merge to `main`, then create and push the release tag:
   ```bash
   git tag v4.1.0
   git push origin v4.1.0
   ```
7. GitHub Actions automatically builds and publishes signed `app-release.apk` and `app-release.aab` for `v4.1.0`. Upload `app-release.aab` to **Google Play Console** (Internal Testing → Production) or distribute `app-release.apk` directly—existing SPENDLY 4.0.0 users update in place with all transactions, wallets, PIN, and cloud sync intact.

---

## Additional Documentation

- `SPENDLY_4_0_MASTER_DELIVERY_REPORT.md` — Full SPENDLY 4.0 architecture, Supabase SQL/RLS guide, Google OAuth setup, and SMS/Play Protect audit.
- `SPENDLY_4_0_SECURITY_AUDIT_REPORT.md` — Complete release security audit report & verification checklist.
