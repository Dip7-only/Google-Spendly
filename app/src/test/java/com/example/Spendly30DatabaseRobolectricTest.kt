package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SpendlyDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AutoIngestOutcome
import com.example.data.repository.SpendlyRepository
import com.example.data.security.KeystoreCrypto
import com.example.domain.model.AutoTrackSource
import com.example.domain.model.BillingCycle
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtRecord
import com.example.domain.model.EmiLoan
import com.example.domain.model.BillType
import com.example.domain.model.RecurringBill
import com.example.domain.model.SubscriptionRecord
import com.example.domain.model.Wallet
import com.example.domain.model.WalletTransfer
import com.example.domain.model.WalletType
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
class Spendly30DatabaseRobolectricTest {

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
    fun `SPENDLY 3_0 Room v4 persists wallets, transfers, EMI, subscriptions, bills, debts, auto-track and v3 backup restore`() = runTest {
        repository.ensureSeeded()
        val wallets = repository.walletsFlow.first()
        assertTrue("Expected 3 default wallets", wallets.size >= 3)

        val customWalletId = repository.saveWallet(
            Wallet(name = "Travel Card", type = WalletType.CARD, openingBalanceMinor = 25000_00L, lowBalanceAlertMinor = 2000_00L)
        )
        val today = DateUtils.todayEpochDay()

        repository.addWalletTransfer(
            WalletTransfer(
                fromWalletId = wallets.first().id,
                toWalletId = customWalletId,
                amountMinor = 5000_00L,
                feeMinor = 0L,
                note = "Top up",
                dateEpochDay = today
            )
        )

        val loanId = repository.saveEmiLoan(
            EmiLoan(
                name = "Bike Loan",
                lenderName = "ICICI",
                principalMinor = 120000_00L,
                annualInterestRatePercent = 10.5,
                emiAmountMinor = 10580_00L,
                tenureMonths = 12,
                startDateEpochDay = today,
                dueDayOfMonth = 5,
                walletId = wallets.first().id
            )
        )
        repository.recordEmiPayment(
            loanId = loanId,
            amountMinor = 10580_00L,
            paidDateEpochDay = today,
            isEarlyPrepayment = false,
            walletId = wallets.first().id,
            logAsExpenseTransaction = true,
            note = "Month 1 EMI"
        )
        assertEquals(1, repository.emiPaymentsFlow.first().size)

        val subId = repository.saveSubscription(
            SubscriptionRecord(
                name = "Spotify Family",
                amountMinor = 179_00L,
                billingCycle = BillingCycle.MONTHLY,
                nextRenewalEpochDay = today + 1,
                walletId = wallets.first().id
            )
        )
        val savedSub = repository.subscriptionsFlow.first().first { it.id == subId }
        repository.payAndAdvanceSubscription(savedSub, logAsExpense = true)
        assertTrue(repository.subscriptionsFlow.first().first { it.id == subId }.nextRenewalEpochDay > today + 1)

        val billId = repository.saveRecurringBill(
            RecurringBill(
                name = "Home Fiber",
                billType = BillType.INTERNET,
                amountMinor = 999_00L,
                frequency = BillingCycle.MONTHLY,
                nextDueEpochDay = today + 2,
                walletId = wallets.first().id
            )
        )
        val savedBill = repository.recurringBillsFlow.first().first { it.id == billId }
        repository.payRecurringBill(savedBill, logAsExpense = true)

        val debtId = repository.saveDebtRecord(
            DebtRecord(personName = "Kabir", direction = DebtDirection.LENT, totalAmountMinor = 3000_00L, note = "Dinner")
        )
        val savedDebt = repository.debtRecordsFlow.first().first { it.id == debtId }
        repository.recordDebtSettlement(savedDebt, 3000_00L, logAsTransaction = true)
        assertTrue(repository.debtRecordsFlow.first().first { it.id == debtId }.isSettled)

        // Automated message ingestion: OTP blocked, real UPI debit queued, duplicate skipped, approve commits ledger entry
        val otpOutcome = repository.ingestAutomatedMessage(
            sender = "HDFCBK",
            rawText = "OTP 992104 for Rs. 500 transaction. Do not share.",
            source = AutoTrackSource.SMS_PARSER,
            autoApproveIfHighConfidence = false
        )
        assertEquals(AutoIngestOutcome.IGNORED_SENSITIVE_OR_IRRELEVANT, otpOutcome)

        val debitOutcome = repository.ingestAutomatedMessage(
            sender = "HDFCBK",
            rawText = "Rs. 420.00 debited from A/c XX1234 at ZOMATO via UPI.",
            source = AutoTrackSource.SMS_PARSER,
            autoApproveIfHighConfidence = false
        )
        assertEquals(AutoIngestOutcome.QUEUED_FOR_CONFIRMATION, debitOutcome)

        val dupOutcome = repository.ingestAutomatedMessage(
            sender = "HDFCBK",
            rawText = "Rs. 420.00 debited from A/c XX1234 at ZOMATO via UPI.",
            source = AutoTrackSource.SMS_PARSER,
            autoApproveIfHighConfidence = false
        )
        assertEquals(AutoIngestOutcome.DUPLICATE_SKIPPED, dupOutcome)

        val pending = repository.pendingAutoTransactionsFlow.first().first()
        val foodCatId = repository.categoriesFlow.first().first { it.name == "Food" }.id
        val defaultMemberId = repository.membersFlow.first().first().id
        repository.approvePendingTransaction(pending, foodCatId, wallets.first().id, defaultMemberId, "Zomato order")
        assertTrue(repository.pendingAutoTransactionsFlow.first().isEmpty())

        // Full v3 encrypted backup & restore round-trip
        val txCountBefore = repository.transactionsFlow.first().size
        assertTrue("Expected at least 5 transactions created", txCountBefore >= 5)

        val backup = repository.exportBackupText("Spendly30Pass!")
        repository.clearAllData()
        assertEquals(0, repository.transactionsFlow.first().size)
        assertEquals(0, repository.emiLoansFlow.first().size)

        val restored = repository.restoreBackupText(backup, "Spendly30Pass!", replaceExisting = true)
        assertEquals(txCountBefore, restored.transactionsRestored)
        assertEquals(1, repository.emiLoansFlow.first().size)
        assertEquals(1, repository.subscriptionsFlow.first().size)
        assertEquals(1, repository.recurringBillsFlow.first().size)
        assertEquals(1, repository.debtRecordsFlow.first().size)
        assertTrue(repository.walletsFlow.first().any { it.name == "Travel Card" })
    }
}
