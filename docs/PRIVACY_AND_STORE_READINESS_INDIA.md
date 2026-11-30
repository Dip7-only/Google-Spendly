# SPENDLY 5.0.0 — Privacy Policy Publication & App Store Readiness Guide (India)

This document outlines the **real remaining manual, legal, and publishing steps** required before releasing **SPENDLY 5.0.0** (`applicationId = com.aistudio.spendly.kpxmvr`, `versionCode = 7`, `versionName = "5.0.0"`) on Google Play or other public distribution channels in India.

> **Important Honesty Notice:** Completing in-app privacy screens and drafting a truthful Privacy Policy does **not** by itself constitute legal advice or legal certification under India's Digital Personal Data Protection Act, 2023 (DPDP Act, 2023) / DPDP Rules, 2025. Qualified legal counsel should review your final published policies before commercial store launch.

---

## 1. Publish the Public Privacy Policy Webpage

Google Play requires a **publicly accessible, non-geofenced HTTPS URL** hosting your Privacy Policy that stays accessible without login.

1. Open `/docs/privacy-policy.html` and replace the 5 bracketed placeholders in **Section 16**:
   - `[PUBLISHER_LEGAL_NAME]`
   - `[PUBLISHER_SUPPORT_EMAIL]`
   - `[GRIEVANCE_OFFICER_NAME]`
   - `[PUBLISHER_PRIVACY_EMAIL]`
   - `[PUBLISHER_WEBSITE_OR_GITHUB_URL]`
2. Host `/docs/privacy-policy.html` on an HTTPS URL — for example:
   - **GitHub Pages:** Repository Settings → Pages → Source: `Deploy from a branch` → Branch `main`, folder `/docs` → resulting URL: `https://<your-username>.github.io/<your-repo>/privacy-policy.html`
   - Or your own verified HTTPS domain (e.g., `https://yourdomain.in/spendly/privacy-policy.html`).
3. Verify the URL returns HTTP `200 OK` in an incognito browser window on mobile and desktop.

---

## 2. Configure Real Build Secrets (Zero Fake Contact Info)

SPENDLY 5.0.0 intentionally refuses to ship hardcoded fake email addresses or dead URLs. Set the following optional build configuration keys in your local `.env` / AI Studio Secrets / GitHub Actions Secrets before building your production release APK/AAB:

| Key | Purpose |
|-----|---------|
| `SUPPORT_EMAIL` | Enables one-tap email launch in Support Center & About SPENDLY |
| `PRIVACY_CONTACT_EMAIL` | Shown in Privacy Policy & used for Privacy Queries in Support Center |
| `PRIVACY_POLICY_URL` | Enables "Open Public Privacy Policy Webpage" button in Privacy Policy screen (must be `https://...`) |
| `DEVELOPER_NAME` | Displayed in About SPENDLY & Legal notices |
| `GRIEVANCE_OFFICER_NAME` | Displayed in Privacy Policy DPDP Grievance Redressal section |
| `GITHUB_RELEASE_REPO` | `owner/repo` used for official App Updates checks & GitHub Issues link |

---

## 3. Accurate Google Play Data Safety Form Mapping

Based on the audited SPENDLY 5.0.0 codebase:

| Question / Data Type | Accurate Declaration for SPENDLY 5.0.0 |
|----------------------|----------------------------------------|
| Does your app collect or share user data? | **Yes — Optional / Conditional only** (if Firebase AI Logic is active and user opts in to Spendly AI; zero data is collected for core offline tracking) |
| Account creation / login required? | **No** (no account creation or login exists in the app) |
| Financial info (User payment info / Purchase history / Other financial info) | Core ledger stays **on-device only**. Only **optional** summarized totals/categories or user-selected receipt images are transmitted to Google Gemini via Firebase AI Logic when the user explicitly enables AI AND grants AI consent. Ephemeral processing; not sold or used for ads. |
| App info & performance / Device or other IDs | Firebase App Check sends device attestation tokens when Spendly AI is invoked (fraud/abuse prevention & security). |
| Data encrypted in transit? | **Yes** (`network_security_config.xml` blocks cleartext HTTP; all network calls use HTTPS/TLS). |
| Can users request data deletion? | **Yes (On-device)** — No remote account exists; users can delete selected records, clear temporary cache, or wipe all app data directly in Settings → Data Management → Manage Financial Data. |
| Advertising / Analytics SDKs | **None** |
| Sensitive Android permissions | **None** (`READ_SMS`, `RECEIVE_SMS`, `CAMERA`, `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `ACCESS_FINE_LOCATION` are NOT declared). |

---

## 4. Remaining Backend, Legal & Store Submission Requirements

1. **Google Play Console Account & Verification:** Verified Google Play Developer account (with D-U-N-S if publishing as an organization) and Play App Signing enrollment.
2. **Production Release Keystore:** Never distribute a Play Store build signed with a development `debug.keystore`. Configure your release keystore secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) in GitHub Actions Secrets before tagging `v5.0.0`.
3. **Firebase App Check Play Integrity Attestation:** Ensure the production SHA-256 certificate fingerprint (from Google Play App Signing) is registered in Firebase Console → Project Settings & App Check (Play Integrity) so Spendly AI requests succeed on Play-distributed builds.
4. **Store Listing Assets:** Feature graphic (1024×500), high-res icon (512×512), phone & tablet screenshots, IARC content rating questionnaire, Target Audience declaration (18+ / Not directed at children), and Financial Features declaration (Confirm SPENDLY is a personal budgeting/expense tracker and NOT a lender, bank, UPI PSP, investment advisor, or cryptocurrency service).
5. **Independent Legal Review (India):** Review final published Privacy Policy, Terms & Conditions, Financial Disclaimer, and Grievance Officer turnaround SLA with legal counsel familiar with the DPDP Act, 2023 and DPDP Rules, 2025.
6. **Optional Future Backend (Only If You Later Add Cloud Accounts/Sync):** Currently SPENDLY has no backend server for financial records. If you ever add cloud sync or user accounts in a future version, you would need a server-side Data Deletion endpoint, web-based account deletion request URL (Play requirement), consent audit logs, breach notification workflow, and an updated Privacy Policy before shipping.
