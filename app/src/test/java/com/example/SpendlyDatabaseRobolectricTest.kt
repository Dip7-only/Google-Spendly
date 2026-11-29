package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SpendlyDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.SpendlyRepository
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.FamilyMember
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.CsvProcessor
import com.example.domain.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SpendlyDatabaseRobolectricTest {

    private lateinit var db: SpendlyDatabase
    private lateinit var repository: SpendlyRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = SpendlyDatabase.createInMemory(context)
        repository = SpendlyRepository(
            db = db,
            settingsStore = SettingsDataStore(context),
            crypto = KeystoreCrypto()
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `seed defaults, save transaction, family member, backup and restore`() = runTest {
        repository.ensureSeeded()
        val categories = repository.categoriesFlow.first()
        val members = repository.membersFlow.first()
        assertTrue(categories.size >= 16)
        assertEquals(1, members.size)

        val partnerId = repository.addFamilyMember(
            FamilyMember(name = "Asha", relationship = "Partner", avatarColorHex = 0xFF10B981)
        )
        val foodId = categories.first { it.name == "Food" }.id

        repository.saveTransaction(
            TransactionRecord(
                type = TransactionType.EXPENSE,
                amountMinor = 35000L,
                categoryId = foodId,
                memberId = partnerId,
                paymentMethod = PaymentMethod.PHONEPE,
                note = "Lunch",
                dateEpochDay = DateUtils.todayEpochDay()
            )
        )

        val savedTxs = repository.transactionsWithDetailsFlow.first()
        assertEquals(1, savedTxs.size)
        assertEquals("Asha", savedTxs.first().member?.name)
        assertEquals("Lunch", savedTxs.first().transaction.note)

        // Export backup & restore into cleared database
        val backupJson = repository.exportBackupText("pass123")
        repository.clearAllData()
        assertEquals(0, repository.transactionsFlow.first().size)

        val restoreSummary = repository.restoreBackupText(backupJson, "pass123", replaceExisting = true)
        assertEquals(1, restoreSummary.transactionsRestored)
        assertEquals(1, repository.transactionsFlow.first().size)

        // Duplicate CSV import prevention check
        val csv = CsvProcessor.exportTransactionsToCsv(repository.transactionsWithDetailsFlow.first())
        val preview = repository.previewCsvImport(csv)
        assertTrue(preview.all { it.isDuplicate })
    }
}
