# SPENDLY — GitHub Release & In-App Update Publishing Guide

This guide explains how to publish signed production releases (`v4.0.0`, `v4.1.0`, `v4.2.0`, `v5.0.0`, …) using GitHub Actions, GitHub Releases, and SPENDLY's built-in **App Updates** compatibility checker.

---

## 1. One-Time Setup (Do Once Before Publishing `v4.0.0`)

### Step 1 — Push SPENDLY 4.0 to Your GitHub Repository
1. In Google AI Studio, open **Settings / Export → Push to GitHub** and select your repository (e.g., `<your-username>/spendly-android`).
2. Confirm that **no** `.env`, `*.jks`, `*.keystore`, or `*.apk` files are committed (`.gitignore` blocks them automatically).

### Step 2 — Generate Your Permanent Release Upload Keystore Locally
Run this **once** on your private computer and keep an encrypted offline backup (loss of this keystore prevents updating existing installations):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```

Base64-encode the keystore for GitHub Actions Secrets, then delete the temporary `.b64` text file immediately after pasting:

```bash
# Linux / Git Bash:
base64 -w 0 my-upload-key.jks > keystore.b64
# macOS:
base64 -i my-upload-key.jks | tr -d '\n' > keystore.b64
```

### Step 3 — Configure GitHub Actions Secrets
Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret Name | Required | Purpose |
|---|---|---|
| `KEYSTORE_BASE64` | **Yes** | Base64 contents of `my-upload-key.jks` (`upload` alias) |
| `STORE_PASSWORD` | **Yes** | Keystore password |
| `KEY_PASSWORD` | **Yes** | Private key password for alias `upload` |
| `SUPABASE_URL` | Optional (Cloud Sync) | `https://<project-ref>.supabase.co` |
| `SUPABASE_ANON_KEY` | Optional (Cloud Sync) | Supabase public anon key (protected by RLS) |
| `GOOGLE_WEB_CLIENT_ID` | Optional (Cloud Sync) | Google Cloud Web OAuth Client ID |

> **Note:** `GITHUB_RELEASE_REPO` is injected automatically from `${{ github.repository }}` by `.github/workflows/release-android.yml` so every release APK automatically checks your official GitHub Releases! (For local AI Studio builds, you can also set `GITHUB_RELEASE_REPO=<owner>/<repo>` in the AI Studio **Secrets panel**.)

---

## 2. Publishing Each New Release (`v4.0.0`, `v4.1.0`, `v4.2.0`, `v5.0.0`)

### Checklist Before Tagging
1. **Keep `applicationId` unchanged:** Must always remain `com.aistudio.spendly.kpxmvr`.
2. **Preserve user data with non-destructive migrations:** If you modified any Room `@Entity`, increment `@Database(..., version = N)` in `SpendlyDatabase.kt` and register `MIGRATION_(N-1)_N` (never use `fallbackToDestructiveMigration()`).
3. **Bump `versionCode` and `versionName` in `app/build.gradle.kts`:**
   - `4.0.0` → `versionCode = 4`
   - `4.1.0` → `versionCode = 5`
   - `4.2.0` → `versionCode = 6`
   - `5.0.0` → `versionCode = 7`
4. **Update the About dialog version text** in `SettingsScreen.kt` and `SettingsDialogs.kt`.
5. **Commit and push to `main`**, and wait for `.github/workflows/build-apk.yml` CI tests to turn green.

### Publish the Version Tag
```bash
git checkout main
git pull origin main
git tag -a v4.1.0 -m "SPENDLY 4.1.0"
git push origin v4.1.0
```

### What GitHub Actions Automatically Does
`.github/workflows/release-android.yml` runs automatically on every `v*.*.*` tag:
1. Verifies `applicationId == com.aistudio.spendly.kpxmvr` and that the git tag matches `versionName` in `app/build.gradle.kts`.
2. Decodes `KEYSTORE_BASE64` into `$RUNNER_TEMP`, verifies alias `upload`, and extracts the **public** certificate SHA-256 fingerprint (never exposing the private key).
3. Injects `GITHUB_RELEASE_REPO=${{ github.repository }}` and configured public client config into a transient `.env`.
4. Runs the complete SPENDLY JVM unit test suite.
5. Builds signed `SPENDLY-v4.1.0-release.apk` and Play Store `SPENDLY-v4.1.0-release.aab`.
6. Computes `SHA256SUMS.txt` and generates official `release-manifest.json` (`applicationId`, `versionName`, `versionCode`, `minSdk`, `apkSha256`, `signingCertSha256`, `releaseNotes`).
7. Publishes the GitHub Release with all 4 verified assets attached, then deletes the temporary keystore and `.env`.

---

## 3. How In-App Updates Work Inside SPENDLY

Inside SPENDLY, users open **Profile & Settings → App Updates** and tap **Check for Updates**:
1. SPENDLY queries `https://api.github.com/repos/<owner>/<repo>/releases/latest` over HTTPS and downloads the official `release-manifest.json` asset.
2. Before offering the **Update Now** button, `ReleaseCompatibilityValidator` verifies:
   - Official HTTPS GitHub host allowlist (`github.com` / `objects.githubusercontent.com`)
   - Exact `applicationId` match (`com.aistudio.spendly.kpxmvr`)
   - Device Android API >= `minSdk`
   - Strictly newer `versionCode` (prevents downgrades)
   - Matching signing certificate SHA-256 (displays an explicit backup warning if switching from a debug install to a release-signed install)
3. SPENDLY displays the latest version, build number, APK size, SHA-256 checksum, compatibility checklist, and full release notes.
4. Tapping **Update Now (Download Official APK)** opens the official HTTPS GitHub Release download in Android's browser so Android handles download & explicit user installation consent—never installing silently or bypassing Android security.
