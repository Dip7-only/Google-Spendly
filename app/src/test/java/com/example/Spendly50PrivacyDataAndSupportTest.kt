package com.example

import com.example.data.legal.LegalDocumentType
import com.example.data.legal.SpendlyLegalContent
import com.example.data.legal.SpendlySupportConfig
import com.example.data.legal.SupportInquiryType
import com.example.data.preferences.AppSettings
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.CsvProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Spendly50PrivacyDataAndSupportTest {

    @Test
    fun csvProcessorExportsIncomeExpenseCategoriesAndBudgetsAccurately() {
        val member = FamilyMember(
            id = 1L,
            name = "Aarav",
            relationship = "Self",
            avatarColorHex = 0xFF10B981L,
            isDefault = true
        )
        val foodCat = Category(
            id = 10L,
            name = "Food & Dining",
            type = TransactionType.EXPENSE,
            iconKey = "restaurant",
            colorHex = 0xFFF97316L,
            isDefault = true
        )
        val salaryCat = Category(
            id = 20L,
            name = "Salary",
            type = TransactionType.INCOME,
            iconKey = "payments",
            colorHex = 0xFF22C55EL,
            isDefault = true
        )

        val day = LocalDate.of(2026, 11, 15).toEpochDay()
        val expenseTx = TransactionWithDetails(
            transaction = TransactionRecord(
                id = 101L,
                amountMinor = 45050L,
                type = TransactionType.EXPENSE,
                categoryId = foodCat.id,
                memberId = member.id,
                paymentMethod = PaymentMethod.GOOGLE_PAY,
                dateEpochDay = day,
                note = "Lunch, \"Cafe\"",
                createdAt = 1000L
            ),
            category = foodCat,
            member = member
        )
        val incomeTx = TransactionWithDetails(
            transaction = TransactionRecord(
                id = 102L,
                amountMinor = 8500000L,
                type = TransactionType.INCOME,
                categoryId = salaryCat.id,
                memberId = member.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                dateEpochDay = day,
                note = "Monthly Salary",
                createdAt = 2000L
            ),
            category = salaryCat,
            member = member
        )

        val allTxs = listOf(expenseTx, incomeTx)

        val incomeCsv = CsvProcessor.exportIncomeTransactionsToCsv(allTxs)
        assertTrue(incomeCsv.contains("Salary"))
        assertTrue(incomeCsv.contains("85000"))
        assertFalse(incomeCsv.contains("Food & Dining"))

        val expenseCsv = CsvProcessor.exportExpenseTransactionsToCsv(allTxs)
        assertTrue(expenseCsv.contains("Food & Dining"))
        assertTrue(expenseCsv.contains("\"Lunch, \"\"Cafe\"\"\""))
        assertFalse(expenseCsv.contains("Monthly Salary"))

        val categoriesCsv = CsvProcessor.exportCategoriesToCsv(listOf(foodCat, salaryCat), allTxs)
        assertTrue(categoriesCsv.startsWith("CategoryId,Name,Type,DefaultOrCustom,TransactionCount,TotalAmount"))
        assertTrue(categoriesCsv.contains("10,Food & Dining,EXPENSE,Default,1,450.50"))
        assertTrue(categoriesCsv.contains("20,Salary,INCOME,Default,1,85000"))

        val budget = Budget(
            id = 5L,
            monthKey = "2026-11",
            categoryId = foodCat.id,
            limitMinor = 1500000L
        )
        val budgetsCsv = CsvProcessor.exportBudgetsToCsv(
            budgets = listOf(budget),
            categories = listOf(foodCat, salaryCat),
            transactions = allTxs
        )
        assertTrue(budgetsCsv.startsWith("Month,Scope,CategoryName,LimitAmount,SpentAmount,RemainingAmount,UtilizationPercent"))
        assertTrue(budgetsCsv.contains("2026-11,Category,Food & Dining,15000,450.50,14549.50,3%"))
    }

    @Test
    fun supportConfigRejectsPlaceholdersAndInvalidUrlsAndValidatesRealValues() {
        val placeholderConfig = SpendlySupportConfig.resolve(
            rawSupportEmail = "SUPPORT_EMAIL_PLACEHOLDER",
            rawPrivacyEmail = "not-an-email",
            rawPrivacyUrl = "http://insecure.example.com/policy",
            rawDeveloperName = "DEVELOPER_NAME_PLACEHOLDER",
            rawGrievanceOfficer = "",
            rawGithubRepo = "GITHUB_RELEASE_REPO_PLACEHOLDER"
        )
        assertNull(placeholderConfig.supportEmail)
        assertNull(placeholderConfig.privacyContactEmail)
        assertNull(placeholderConfig.privacyPolicyUrl)
        assertNull(placeholderConfig.developerName)
        assertNull(placeholderConfig.grievanceOfficerName)
        assertNull(placeholderConfig.githubRepoSlug)
        assertNull(placeholderConfig.githubIssuesUrl)
        assertFalse(placeholderConfig.hasAnyDirectChannel)

        val validConfig = SpendlySupportConfig.resolve(
            rawSupportEmail = "support@spendly.example",
            rawPrivacyEmail = "privacy@spendly.example",
            rawPrivacyUrl = "https://spendly.example/privacy-policy.html",
            rawDeveloperName = "Spendly Labs",
            rawGrievanceOfficer = "Ananya Sharma",
            rawGithubRepo = "spendly-org/spendly-android"
        )
        assertEquals("support@spendly.example", validConfig.supportEmail)
        assertEquals("privacy@spendly.example", validConfig.privacyContactEmail)
        assertEquals("https://spendly.example/privacy-policy.html", validConfig.privacyPolicyUrl)
        assertEquals("Spendly Labs", validConfig.developerName)
        assertEquals("Ananya Sharma", validConfig.grievanceOfficerName)
        assertEquals("https://github.com/spendly-org/spendly-android/issues/new", validConfig.githubIssuesUrl)
        assertEquals("privacy@spendly.example", validConfig.effectiveEmailFor(SupportInquiryType.PRIVACY_QUERY))
        assertEquals("support@spendly.example", validConfig.effectiveEmailFor(SupportInquiryType.BUG_REPORT))
        assertTrue(validConfig.hasAnyDirectChannel)
    }

    @Test
    fun supportDiagnosticMessageContainsNoFinancialDataAndRespectsToggle() {
        val withDiagnostics = SpendlySupportConfig.buildSupportMessageBody(
            inquiryType = SupportInquiryType.BUG_REPORT,
            userMessage = "Chart flickered on landscape",
            includeDiagnostics = true,
            appVersionName = "5.0.0",
            appVersionCode = 7,
            androidRelease = "15",
            sdkInt = 35,
            deviceLabel = "Pixel Test",
            isOnline = true
        )
        assertTrue(withDiagnostics.contains("Chart flickered on landscape"))
        assertTrue(withDiagnostics.contains("App: SPENDLY v5.0.0"))
        assertTrue(withDiagnostics.contains("No transactions, balances, PINs"))

        val withoutDiagnostics = SpendlySupportConfig.buildSupportMessageBody(
            inquiryType = SupportInquiryType.FEEDBACK,
            userMessage = "Great offline experience",
            includeDiagnostics = false,
            appVersionName = "5.0.0",
            appVersionCode = 7,
            androidRelease = "15",
            sdkInt = 35,
            deviceLabel = "Pixel Test",
            isOnline = false
        )
        assertTrue(withoutDiagnostics.contains("Great offline experience"))
        assertFalse(withoutDiagnostics.contains("Non-Sensitive App Diagnostics"))
    }

    @Test
    fun legalContentCoversAllSixDocumentsIndianDpdpActAndOpenSourceLicences() {
        val cfg = SpendlySupportConfig.resolve("", "", "", "", "", "")
        LegalDocumentType.entries.forEach { docType ->
            val sections = SpendlyLegalContent.sectionsFor(docType, cfg)
            assertTrue("Expected sections for $docType", sections.isNotEmpty())
            sections.forEach { section ->
                assertTrue(section.heading.isNotBlank())
                assertTrue(section.body.isNotBlank())
            }
        }

        val privacyText = SpendlyLegalContent.sectionsFor(LegalDocumentType.PRIVACY_POLICY, cfg)
            .joinToString("\n") { "${it.heading}\n${it.body}\n${it.bullets.joinToString("\n")}" }
        assertTrue(privacyText.contains("Digital Personal Data Protection Act, 2023"))
        assertTrue(privacyText.contains("DPDP Rules, 2025"))
        assertTrue(privacyText.contains("PBKDF2-HMAC-SHA256"))
        assertTrue(privacyText.contains("AES-256-GCM"))
        assertTrue(privacyText.contains("Firebase AI Logic"))
        assertTrue(privacyText.contains("Grievance"))

        val disclaimerText = SpendlyLegalContent.sectionsFor(LegalDocumentType.FINANCIAL_DISCLAIMER, cfg)
            .joinToString("\n") { "${it.heading}\n${it.body}\n${it.bullets.joinToString("\n")}" }
        assertTrue(disclaimerText.contains("NOT a bank", ignoreCase = true))
        assertTrue(disclaimerText.contains("RBI-regulated"))
        assertTrue(disclaimerText.contains("SEBI-registered"))

        assertTrue(SpendlyLegalContent.dataUsageMatrix.size >= 5)
        assertTrue(SpendlyLegalContent.openSourceLibraries.size >= 8)
        assertTrue(SpendlyLegalContent.faqItems.size >= 6)
    }

    @Test
    fun appSettingsV5DefaultsArePrivacySafeAndOptIn() {
        val defaults = AppSettings()
        assertFalse(defaults.pinLockEnabled)
        assertFalse(defaults.biometricEnabled)
        assertFalse(defaults.aiConsentGranted)
        assertFalse(defaults.autoTrackingEnabled)
        assertEquals("", defaults.privacyPolicyAcceptedVersion)
        assertEquals(0L, defaults.privacyPolicyAcceptedAtMillis)
        assertEquals("", defaults.lastBackupStatus)
        assertEquals("", defaults.lastBackupMessage)
    }
}
