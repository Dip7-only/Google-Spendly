package com.example.data.legal

enum class LegalDocumentType(
    val title: String,
    val shortSubtitle: String,
    val badgeLabel: String
) {
    PRIVACY_POLICY(
        title = "Privacy Policy",
        shortSubtitle = "Local-first storage, DPDP Act 2023 & Rules 2025 disclosures, rights & consent",
        badgeLabel = "Policy v5.0.0"
    ),
    TERMS_CONDITIONS(
        title = "Terms & Conditions",
        shortSubtitle = "Usage rules, user responsibilities, availability & limitation of liability",
        badgeLabel = "Terms v5.0.0"
    ),
    FINANCIAL_DISCLAIMER(
        title = "Financial Disclaimer",
        shortSubtitle = "Personal finance tracking only — not banking or regulated investment advice",
        badgeLabel = "Important Notice"
    ),
    DATA_COLLECTION_USAGE(
        title = "Data Collection & Usage",
        shortSubtitle = "Exact breakdown of on-device data, optional AI processing & consent controls",
        badgeLabel = "Verified Audit"
    ),
    THIRD_PARTY_SERVICES(
        title = "Third-Party Services",
        shortSubtitle = "Firebase AI Logic, App Check, GitHub Releases API & zero ad/tracker verification",
        badgeLabel = "Zero Ads / Trackers"
    ),
    OPEN_SOURCE_LICENCES(
        title = "Open-Source Licences",
        shortSubtitle = "Third-party open-source libraries bundled in SPENDLY 5.0.0",
        badgeLabel = "Apache 2.0"
    )
}

data class LegalSection(
    val heading: String,
    val body: String,
    val bullets: List<String> = emptyList()
)

data class DataUsageItem(
    val category: String,
    val dataPoints: String,
    val storageLocation: String,
    val isOptional: Boolean,
    val controlHow: String
)

data class OpenSourceLibraryNotice(
    val name: String,
    val author: String,
    val licence: String,
    val purpose: String
)

data class FaqItem(
    val id: String,
    val question: String,
    val answer: String,
    val category: String
)

/**
 * Code-verified legal, privacy, disclaimer, third-party, licence, and FAQ content for SPENDLY 5.0.0.
 * Every factual claim directly reflects the audited Android source code and manifest.
 */
object SpendlyLegalContent {

    const val POLICY_VERSION = "5.0.0"
    const val LAST_UPDATED_DISPLAY = "30 November 2026"

    fun sectionsFor(
        type: LegalDocumentType,
        supportConfig: ResolvedSupportConfig = SpendlySupportConfig.current()
    ): List<LegalSection> = when (type) {
        LegalDocumentType.PRIVACY_POLICY -> privacyPolicySections(supportConfig)
        LegalDocumentType.TERMS_CONDITIONS -> termsAndConditionsSections(supportConfig)
        LegalDocumentType.FINANCIAL_DISCLAIMER -> financialDisclaimerSections()
        LegalDocumentType.DATA_COLLECTION_USAGE -> dataCollectionSummarySections()
        LegalDocumentType.THIRD_PARTY_SERVICES -> thirdPartyServicesSections()
        LegalDocumentType.OPEN_SOURCE_LICENCES -> openSourceLicenceHeaderSections()
    }

    private fun privacyPolicySections(config: ResolvedSupportConfig): List<LegalSection> {
        val contactLine = config.privacyContactEmail ?: config.supportEmail
            ?: "Not yet configured in this build — publisher must configure PRIVACY_CONTACT_EMAIL / SUPPORT_EMAIL and a publicly hosted Privacy Policy URL before public app store release."
        val devLine = config.developerName
            ?: "Independent Publisher Build (configure DEVELOPER_NAME before public store publishing)"
        val grievanceLine = config.grievanceOfficerName
            ?: "To be designated by the publisher before public Indian store release (configure GRIEVANCE_OFFICER_NAME & PRIVACY_CONTACT_EMAIL)"

        return listOf(
            LegalSection(
                heading = "1. Overview & Local-First Architecture",
                body = "SPENDLY (Version $POLICY_VERSION) is an offline-first personal and family expense management Android application. SPENDLY does not require user accounts, login, registration, phone numbers, or email sign-up. Your financial records are created and stored locally on your Android device.",
                bullets = listOf(
                    "Last Updated: $LAST_UPDATED_DISPLAY (Policy Version $POLICY_VERSION)",
                    "Publisher / Data Fiduciary: $devLine",
                    "Account Requirement: None — direct access to your local Dashboard with zero login"
                )
            ),
            LegalSection(
                heading = "2. Information Stored by SPENDLY (On-Device)",
                body = "All financial and household records you enter or import are stored inside SPENDLY's private on-device Room SQLite database (spendly.db) and Android DataStore preferences (spendly_settings).",
                bullets = listOf(
                    "Financial Records: Income and expense transactions (amount, date, category, payment method, encrypted notes), multi-wallet balances and transfers, monthly/category budgets, savings goals, EMI/loan schedules, subscriptions, recurring bills, debt split records, and saved monthly recaps.",
                    "Household Profile Labels: Optional local display names and relationship labels you create for family members (e.g., \"Me\") — stored strictly on-device and never uploaded as user accounts.",
                    "App Preferences & Optional Security State: Currency, theme, language, notification preferences, privacy policy acceptance version/timestamp, optional AI consent flag, and (only if you enable App Lock) a salted PBKDF2-HMAC-SHA256 hash of your 6-digit PIN wrapped with Android Keystore.",
                    "Optional Payment Notification Auto-Track: Only if you explicitly grant Android Notification Access AND turn on Auto-Track, SPENDLY parses notifications from allowlisted bank/UPI/messaging apps on-device to queue draft transactions. Messages containing OTPs, PINs, passwords, or CVVs are immediately discarded and never stored."
                )
            ),
            LegalSection(
                heading = "3. Personal Information & Restricted Data Never Collected",
                body = "SPENDLY is designed with data minimization and does NOT collect or request banking credentials or invasive device permissions.",
                bullets = listOf(
                    "SPENDLY never asks for or stores UPI PINs, ATM PINs, OTPs, net-banking passwords, or card CVVs.",
                    "SPENDLY does NOT declare READ_SMS, RECEIVE_SMS, CAMERA, READ_EXTERNAL_STORAGE, READ_MEDIA_IMAGES, ACCESS_FINE_LOCATION, or Face Recognition permissions.",
                    "Receipt scanning uses the zero-permission Android Photo Picker so SPENDLY can only read the single image you explicitly select."
                )
            ),
            LegalSection(
                heading = "4. Purpose of Processing",
                body = "Your data is processed exclusively to deliver the features you choose to use:",
                bullets = listOf(
                    "Tracking daily income, expenses, wallets, EMIs, subscriptions, bills, budgets, and savings goals offline.",
                    "Generating local charts, analytics, CSV exports, Excel workbooks, PDF reports, and Monthly Recaps.",
                    "Triggering local budget threshold (50%/80%/100%), bill, EMI, and low-balance reminder notifications via WorkManager.",
                    "Providing optional Spendly AI chat, insights, budget plans, savings coaching, natural-language entry, and receipt scanning ONLY when you enable Spendly AI and grant explicit AI consent.",
                    "Checking official GitHub Release metadata ONLY when you manually check for app updates."
                )
            ),
            LegalSection(
                heading = "5. Local Storage vs. External / Cloud Processing",
                body = "SPENDLY does NOT operate a remote financial database or automatic cloud sync backend in Version $POLICY_VERSION. No financial data leaves your device unless you actively invoke an optional network feature or manually export/share a file.",
                bullets = listOf(
                    "Local Storage: Room SQLite database and DataStore reside in Android's private app sandbox with android:allowBackup=\"false\" to prevent unencrypted system ADB/cloud extraction.",
                    "Optional Spendly AI (External Processing): When BOTH Spendly AI is enabled AND you grant AI Financial Summary Consent, SPENDLY transmits sanitized financial summary figures (monthly totals, category totals, goals — with regex redaction of card numbers, PINs, OTPs, and passwords) or a resized receipt photo to Google's Gemini API via Firebase AI Logic with Firebase App Check attestation.",
                    "Optional App Update Check: When you tap Check for Updates (and a GitHub repository is configured), SPENDLY sends a standard HTTPS GET request to GitHub's public Releases API (api.github.com) containing only the SPENDLY version User-Agent header — zero financial or personal data is sent.",
                    "Manual Exports & Backups: CSV, PDF, Excel, and .spendly backup files are saved only to the location you choose through Android's Storage Access Framework."
                )
            ),
            LegalSection(
                heading = "6. Analytics, Advertising & Crash Reporting",
                body = "Based on direct inspection of SPENDLY 5.0.0's dependencies and manifest:",
                bullets = listOf(
                    "Analytics SDKs: None implemented (no Google Analytics, Firebase Analytics, or Mixpanel).",
                    "Crash Reporting SDKs: None implemented (no Firebase Crashlytics or Sentry).",
                    "Advertising / Tracking SDKs: None implemented (zero AdMob, zero ad IDs, zero behavioral tracking)."
                )
            ),
            LegalSection(
                heading = "7. Data Security Measures (Verified)",
                body = "SPENDLY implements verifiable Android security controls without making overstated security claims:",
                bullets = listOf(
                    "Transaction Notes Encryption: Transaction notes stored in Room (noteEncrypted) are encrypted with Android Keystore AES-256-GCM where Keystore hardware/software is available. Numeric amounts, dates, categories, and wallet names remain in Android's sandboxed private Room database.",
                    "App Lock (Optional, OFF by default): 6-digit PINs are never stored in plain text; they are hashed with salted PBKDF2-HMAC-SHA256 (120,000 iterations), wrapped with Android Keystore AES-256-GCM, and protected by a 5-attempt 30-second lockout.",
                    "Biometrics: Strict Fingerprint-only unlock via Android BiometricPrompt (BIOMETRIC_STRONG) bound to an Android Keystore key invalidated if device fingerprints change. Face Unlock is excluded.",
                    "Backup Encryption: Manual .spendly backups exported with a passphrase are encrypted using AES-256-GCM (PBKDF2-HMAC-SHA256, 100,000 iterations). Exports saved without a passphrase and automatic local device snapshots in private app storage are stored as JSON inside Android's sandbox.",
                    "Network Security: Cleartext HTTP traffic is blocked system-wide via Android network_security_config.xml (HTTPS/TLS enforced)."
                )
            ),
            LegalSection(
                heading = "8. Data Retention & Data Deletion",
                body = "Because SPENDLY stores your data locally on your device, you retain complete control over retention and deletion:",
                bullets = listOf(
                    "Retention: Financial records remain on your device until you edit or delete them, clear app storage, or uninstall SPENDLY.",
                    "Selective & Complete Deletion: Inside Settings -> Data Management -> Manage Financial Data, you can clear temporary cache & AI session memory, delete selected transactions, or permanently erase all financial records with explicit confirmation.",
                    "No Remote Account to Delete: Because SPENDLY 5.0.0 has no server-side user account or cloud ledger, erasing local data or uninstalling the app permanently removes your records from SPENDLY."
                )
            ),
            LegalSection(
                heading = "9. Your Rights Under India's DPDP Act, 2023 & DPDP Rules, 2025",
                body = "For users in India, SPENDLY's privacy controls are designed with reference to the Digital Personal Data Protection Act, 2023 (DPDP Act) and Digital Personal Data Protection Rules, 2025. Because SPENDLY operates locally without a central server storing your personal data, you can exercise most rights directly inside the app:",
                bullets = listOf(
                    "Right to Notice & Access: View exact data stored and export all transactions, income, expenses, categories, and budgets in CSV/PDF formats anytime.",
                    "Right to Correction & Erasure: Edit any transaction, budget, wallet, or profile, delete selected records, or erase all local records immediately.",
                    "Right to Withdraw Consent: Grant or withdraw optional AI Financial Summary Consent, Spendly AI access, Notification Auto-Track, and Notification permissions at any time in Privacy Controls without losing core offline expense tracking.",
                    "Right to Grievance Redressal: Reach the publisher's privacy contact / Grievance Officer (once published for store release) regarding any privacy concern."
                )
            ),
            LegalSection(
                heading = "10. Privacy Contact, Grievance Officer & Policy History",
                body = "Contact details are loaded strictly from the build's official publisher configuration:",
                bullets = listOf(
                    "Privacy Contact: $contactLine",
                    "Grievance Officer (India DPDP): $grievanceLine",
                    "Policy Update History: v5.0.0 ($LAST_UPDATED_DISPLAY) — Initial comprehensive Privacy & Legal Center, DPDP Act 2023 / Rules 2025 disclosures, consent tracking, and verified local-first architecture documentation."
                )
            )
        )
    }

    private fun termsAndConditionsSections(config: ResolvedSupportConfig): List<LegalSection> {
        val contact = config.supportEmail ?: config.privacyContactEmail
            ?: "Publisher support contact pending configuration in build secrets."
        return listOf(
            LegalSection(
                heading = "1. Acceptance of Terms",
                body = "By installing, opening, or using SPENDLY (Version $POLICY_VERSION), you agree to these Terms & Conditions. If you do not agree with these terms, please discontinue use and uninstall the application."
            ),
            LegalSection(
                heading = "2. Permitted Use & Rules",
                body = "SPENDLY is provided as a personal and household expense tracking, budgeting, and financial organization tool.",
                bullets = listOf(
                    "Use SPENDLY lawfully for personal, family, or household record-keeping.",
                    "Do not reverse-engineer, abuse Firebase AI Logic rate limits, or attempt to bypass App Check attestation.",
                    "Do not enter confidential banking credentials (UPI PINs, OTPs, net-banking passwords, or CVVs) into transaction notes or AI prompts."
                )
            ),
            LegalSection(
                heading = "3. User Responsibilities & Data Accuracy",
                body = "You are solely responsible for the accuracy, completeness, and legality of all transactions, wallet balances, EMI details, budgets, and CSV imports entered into SPENDLY.",
                bullets = listOf(
                    "You are responsible for maintaining regular passphrase-encrypted backups (.spendly) if you wish to safeguard records against device loss, damage, or uninstallation.",
                    "If you enable the optional 6-digit PIN Lock, you are responsible for remembering your PIN. Because SPENDLY has no login server, forgotten PINs cannot be reset remotely."
                )
            ),
            LegalSection(
                heading = "4. Financial Information Accuracy",
                body = "SPENDLY calculates balances, category breakdowns, net worth, EMI schedules, and monthly recaps mathematically from the data present on your device. Incorrect, duplicate, or missing entries will affect calculated summaries and reports."
            ),
            LegalSection(
                heading = "5. Service Availability & Optional Online Features",
                body = "Core expense tracking, budgets, wallets, reports, CSV/PDF export, and local backups work offline on your device without server dependency. Optional features (Spendly AI powered by Firebase AI Logic and GitHub Release update checks) require an active internet connection and depend on third-party service availability, which may change or experience downtime."
            ),
            LegalSection(
                heading = "6. Account Responsibilities",
                body = "SPENDLY Version $POLICY_VERSION does not create, require, or maintain user accounts, login credentials, or remote user profiles. All household profiles you configure inside Settings exist strictly as local labels on your device."
            ),
            LegalSection(
                heading = "7. Limitation of Liability",
                body = "To the maximum extent permitted by applicable law, SPENDLY and its developer are provided on an \"as is\" and \"as available\" basis without warranties of any kind. Neither SPENDLY nor its developer shall be liable for indirect, incidental, or consequential damages, financial losses, tax penalties, missed bill/EMI payments, or data loss resulting from device failure, uninstallation without backup, or reliance on calculated figures or AI-generated suggestions."
            ),
            LegalSection(
                heading = "8. Changes to the Service & Terms",
                body = "Features, optional AI capabilities, and these Terms may be updated in future SPENDLY releases. Material changes will update the version number and date shown inside Privacy & Legal Center."
            ),
            LegalSection(
                heading = "9. Termination & Data Deletion",
                body = "You may stop using SPENDLY at any time. You can permanently delete selected records or erase all local data inside Settings -> Data Management -> Manage Financial Data, or uninstall SPENDLY from Android to remove all sandboxed app data."
            ),
            LegalSection(
                heading = "10. Contact Information",
                body = "For questions about these Terms & Conditions, contact: $contact"
            )
        )
    }

    private fun financialDisclaimerSections(): List<LegalSection> = listOf(
        LegalSection(
            heading = "Personal Finance Tracking Tool Only",
            body = "SPENDLY is a personal and family finance management, budgeting, and expense tracking application. SPENDLY is NOT a bank, non-banking financial company (NBFC), UPI payment service provider, investment broker, or RBI-regulated financial institution."
        ),
        LegalSection(
            heading = "Accuracy Depends on User-Entered Data",
            body = "All dashboard totals, wallet balances, cash-flow analytics, EMI amortization schedules, budget progress bars, CSV/PDF reports, and Monthly Recaps are computed strictly from the information you enter, import, or approve inside the app. SPENDLY cannot guarantee financial accuracy if transactions, opening balances, interest rates, or imported CSV rows are incomplete or entered inaccurately."
        ),
        LegalSection(
            heading = "No Guaranteed Investment Returns",
            body = "SPENDLY does not offer financial products, execute money transfers, or guarantee savings outcomes or investment returns. Any projections (such as savings goal timelines, EMI prepayment estimates, or Spendly AI suggestions) are educational estimates only."
        ),
        LegalSection(
            heading = "Not Professional Financial, Tax, or Legal Advice",
            body = "Nothing inside SPENDLY — including financial health scores, budget plans, savings coaching, or AI-generated narratives — constitutes certified financial planning, investment advice, accounting, tax advice, or legal counsel. Consult a qualified professional (such as a SEBI-registered investment adviser or Chartered Accountant) before making major financial, loan, or tax decisions."
        ),
        LegalSection(
            heading = "Independent Verification Required",
            body = "Always verify important balances, loan payoff amounts, bill due dates, tax records, and bank statements directly with your official bank, lender, or payment provider."
        )
    )

    private fun dataCollectionSummarySections(): List<LegalSection> = listOf(
        LegalSection(
            heading = "Transparent Data Processing Summary",
            body = "Every data category below has been verified directly against SPENDLY 5.0.0's Room database schema, DataStore preferences, and network clients. Use the Privacy Controls below to manage optional processing at any time."
        )
    )

    val dataUsageMatrix: List<DataUsageItem> = listOf(
        DataUsageItem(
            category = "Transactions, Wallets & Budgets",
            dataPoints = "Amounts, dates, categories, payment methods, encrypted notes, wallet balances, transfers, budgets, savings goals, EMIs, subscriptions, bills, and debt splits.",
            storageLocation = "On-device Room SQLite (spendly.db) inside private sandbox. Transaction notes encrypted via Android Keystore AES-256-GCM.",
            isOptional = false,
            controlHow = "Export as CSV/PDF/Backup or delete selected/all records in Data Management Center."
        ),
        DataUsageItem(
            category = "Local Family Profiles & Preferences",
            dataPoints = "Household member display names/labels, currency, theme, language, notification settings, and policy acceptance version/timestamp.",
            storageLocation = "On-device Room SQLite & Android DataStore (spendly_settings). Never uploaded to a login server.",
            isOptional = false,
            controlHow = "Edit anytime in Settings or erase via Manage Financial Data."
        ),
        DataUsageItem(
            category = "App Lock Credentials (PIN & Biometrics)",
            dataPoints = "Salted PBKDF2-HMAC-SHA256 (120k) hash of 6-digit PIN wrapped with Android Keystore; Android BiometricPrompt strong fingerprint key.",
            storageLocation = "On-device DataStore & Android Keystore hardware/secure storage. Raw PIN and biometric templates are never stored.",
            isOptional = true,
            controlHow = "OFF by default. Enable, change, or turn off anytime in Security Center."
        ),
        DataUsageItem(
            category = "Optional Spendly AI & Receipt Scanning",
            dataPoints = "Sanitized monthly totals, category totals, goals, your AI chat prompt, or a single user-picked receipt photo (resized to <=1280px).",
            storageLocation = "Sent over HTTPS to Google Gemini via Firebase AI Logic + App Check only when AI is enabled AND you grant AI consent. In-memory chat cache is local.",
            isOptional = true,
            controlHow = "AI consent is OFF by default. Withdraw consent, pause AI, or clear AI session cache anytime."
        ),
        DataUsageItem(
            category = "Optional Payment Notification Auto-Track",
            dataPoints = "Notification text from allowlisted bank/UPI/messaging apps parsed strictly on-device. OTPs, PINs, and passwords are discarded immediately.",
            storageLocation = "Pending drafts stored locally in Room (pending_auto_transactions). Never sent to any server.",
            isOptional = true,
            controlHow = "OFF by default. Requires Android Notification Access + in-app toggle; disable anytime."
        ),
        DataUsageItem(
            category = "Optional GitHub Update Checks",
            dataPoints = "App version User-Agent header only (no financial or personal records).",
            storageLocation = "HTTPS GET to GitHub Releases API only when you tap Check for Updates (if repo is configured).",
            isOptional = true,
            controlHow = "Manual trigger only — never runs automatic silent installs."
        )
    )

    private fun thirdPartyServicesSections(): List<LegalSection> = listOf(
        LegalSection(
            heading = "1. Firebase AI Logic (Google Gemini API) — Optional",
            body = "Used strictly for optional Spendly AI features (Chat, Smart Insights, Budget Planner, Savings Coach, Natural-Language Entry, Report Narrative, Monthly Recap Analysis, and Receipt Photo Scanning).",
            bullets = listOf(
                "Trigger: Only active if you enable Spendly AI AND explicitly grant AI Financial Summary Consent AND tap an AI action.",
                "Data Sent: Sanitized summary totals, your prompt text, or the receipt image you choose via Android Photo Picker. Regex redaction strips card numbers, PINs, OTPs, and passwords.",
                "Provider: Google LLC (Firebase / Gemini API)."
            )
        ),
        LegalSection(
            heading = "2. Firebase App Check (reCAPTCHA Enterprise) — Security Attestation",
            body = "Protects optional Firebase AI Logic requests from unauthorized traffic by verifying app integrity when contacting Firebase AI endpoints. No financial ledger records are shared with App Check."
        ),
        LegalSection(
            heading = "3. GitHub Releases REST API — Optional Manual Update Checks",
            body = "Used exclusively inside App Updates when you tap Check for Updates and a repository slug is configured.",
            bullets = listOf(
                "Endpoint: https://api.github.com/repos/<owner>/<repo>/releases/latest",
                "Data Sent: Standard HTTPS headers with SPENDLY version User-Agent only. Zero financial or personal user data.",
                "Downloads open in Android's browser so Android handles installation consent."
            )
        ),
        LegalSection(
            heading = "4. Android Platform APIs (On-Device)",
            body = "SPENDLY uses standard on-device Android libraries with zero external transmission: Android Keystore, BiometricPrompt (Fingerprint-only), Storage Access Framework (SAF), Android Photo Picker, WorkManager, and NotificationManager."
        ),
        LegalSection(
            heading = "5. Services Verified as NOT Integrated",
            body = "Direct audit of app/build.gradle.kts and AndroidManifest.xml confirms SPENDLY 5.0.0 does NOT include:",
            bullets = listOf(
                "No Advertising SDKs (no AdMob, Unity Ads, Meta Audience Network).",
                "No Analytics or Telemetry SDKs (no Firebase Analytics, Mixpanel, Amplitude).",
                "No Crash Reporting SDKs (no Crashlytics, Sentry).",
                "No Cloud Login / Remote Financial Database (no Google Sign-In, Supabase Auth, or Firestore active).",
                "No Bank Account Aggregator or SMS-scraping SDKs."
            )
        )
    )

    private fun openSourceLicenceHeaderSections(): List<LegalSection> = listOf(
        LegalSection(
            heading = "Open-Source Software Attribution",
            body = "SPENDLY is built with trusted open-source Kotlin and Android libraries. All third-party libraries listed below were verified directly against app/build.gradle.kts and gradle/libs.versions.toml. Most listed libraries are distributed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0)."
        )
    )

    val openSourceLibraries: List<OpenSourceLibraryNotice> = listOf(
        OpenSourceLibraryNotice(
            name = "Kotlin Standard Library, Coroutines & Kotlinx Serialization",
            author = "JetBrains s.r.o. and Kotlin Contributors",
            licence = "Apache License 2.0",
            purpose = "Core language runtime, structured concurrency, reactive Flows, and JSON serialization for encrypted backups & release manifests."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX Jetpack Compose & Material 3",
            author = "The Android Open Source Project (Google)",
            licence = "Apache License 2.0",
            purpose = "Declarative UI, Material Design 3 components, adaptive layouts, and Material Icons."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX Navigation Compose",
            author = "The Android Open Source Project",
            licence = "Apache License 2.0",
            purpose = "Type-safe screen navigation and back-stack management."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX Room Persistence Library",
            author = "The Android Open Source Project",
            licence = "Apache License 2.0",
            purpose = "Local on-device SQLite database (v5) storing financial records with non-destructive migrations."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX DataStore Preferences",
            author = "The Android Open Source Project",
            licence = "Apache License 2.0",
            purpose = "Local app preferences, privacy consent state, and Keystore-wrapped PIN hash storage."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX Biometric",
            author = "The Android Open Source Project",
            licence = "Apache License 2.0",
            purpose = "Hardware-backed Fingerprint-only BiometricPrompt authentication (BIOMETRIC_STRONG)."
        ),
        OpenSourceLibraryNotice(
            name = "AndroidX WorkManager & Core-KTX / Lifecycle",
            author = "The Android Open Source Project",
            licence = "Apache License 2.0",
            purpose = "Offline periodic budget/EMI/bill checks, automatic local snapshots, and lifecycle-aware state."
        ),
        OpenSourceLibraryNotice(
            name = "OkHttp",
            author = "Square, Inc.",
            licence = "Apache License 2.0",
            purpose = "HTTPS client used strictly for manual GitHub Release metadata update checks."
        ),
        OpenSourceLibraryNotice(
            name = "Firebase Android SDK (Firebase AI Logic & App Check)",
            author = "Google LLC",
            licence = "Apache License 2.0",
            purpose = "Optional Gemini AI features and App Check request attestation when enabled with user consent."
        )
    )

    val faqItems: List<FaqItem> = listOf(
        FaqItem(
            id = "offline",
            category = "General & Offline",
            question = "Does SPENDLY work completely offline without an account?",
            answer = "Yes. SPENDLY 5.0.0 requires no login or registration. Adding transactions, managing wallets, EMIs, subscriptions, budgets, charts, PDF/CSV exports, and encrypted local backups all work 100% offline. Internet is only needed if you optionally use Spendly AI or check for app updates."
        ),
        FaqItem(
            id = "backup_duplicates",
            category = "Backup & Restore",
            question = "Will restoring a backup overwrite my existing transactions or create duplicates?",
            answer = "By default, SPENDLY uses Safe Merge mode when restoring a .spendly or JSON backup: it preserves your existing records and automatically skips duplicate transactions, wallets, categories, budgets, goals, EMIs, subscriptions, bills, and debts. Existing records are only overwritten if you explicitly enable 'Replace existing data' and confirm."
        ),
        FaqItem(
            id = "export_formats",
            category = "Data Export",
            question = "What formats can I export my financial data in?",
            answer = "Inside Settings -> Data Management -> Export Data, you can export All Transactions (CSV), Income Records (CSV), Expense Records (CSV), Category Summaries (CSV), Budget Details (CSV), Financial Reports (PDF), and full Excel (.xls) workbooks directly to your device via Android's file picker."
        ),
        FaqItem(
            id = "pin_fingerprint",
            category = "Security",
            question = "How does App Lock work, and why is Face Unlock disabled?",
            answer = "App Lock is optional and OFF by default. When you enable a 6-digit PIN in Security Center, your PIN is hashed with PBKDF2-HMAC-SHA256 (120,000 iterations) and wrapped with Android Keystore. For stronger financial security, SPENDLY permits hardware Fingerprint unlock (BIOMETRIC_STRONG) only and intentionally excludes Face Unlock."
        ),
        FaqItem(
            id = "ai_privacy",
            category = "Privacy & AI",
            question = "Is my financial data sent to AI automatically?",
            answer = "No. AI Financial Summary Consent is OFF by default. SPENDLY only sends sanitized totals or a receipt photo you select when BOTH Spendly AI is enabled AND you explicitly grant AI consent AND tap an AI action. You can withdraw consent anytime in Privacy Controls."
        ),
        FaqItem(
            id = "auto_track",
            category = "Automation",
            question = "Does SPENDLY read my SMS inbox or OTPs?",
            answer = "No. SPENDLY does not declare READ_SMS or RECEIVE_SMS permissions. Optional Auto-Track uses Android Notification Access only if you opt in, inspects only allowlisted bank/UPI apps on-device, and immediately ignores OTPs, PINs, and password alerts."
        ),
        FaqItem(
            id = "delete_data",
            category = "Data Deletion",
            question = "How do I delete specific transactions or wipe all my data?",
            answer = "Go to Settings -> Data Management -> Manage Financial Data. You can clear temporary cache & AI session history, multi-select and delete specific transactions, or permanently delete all financial records after confirming."
        )
    )
}
