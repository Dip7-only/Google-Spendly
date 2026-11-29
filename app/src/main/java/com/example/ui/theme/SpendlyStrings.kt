package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.domain.model.AppLanguage

@Immutable
data class SpendlyLocalizedStrings(
    val navHome: String,
    val navFinance: String,
    val navReports: String,
    val navProfile: String,
    val totalBalance: String,
    val totalIncome: String,
    val totalExpense: String,
    val netWorth: String,
    val addExpense: String,
    val addIncome: String,
    val wallets: String,
    val calendar: String,
    val emiLoans: String,
    val subscriptions: String,
    val bills: String,
    val budgets: String,
    val savings: String,
    val spendlyAi: String,
    val autoTrack: String,
    val splitExpense: String,
    val debts: String,
    val recentTransactions: String,
    val viewAll: String,
    val quickActions: String
)

private val EnglishStrings = SpendlyLocalizedStrings(
    navHome = "Home",
    navFinance = "Finance",
    navReports = "Reports",
    navProfile = "Profile",
    totalBalance = "Total Balance",
    totalIncome = "Total Income",
    totalExpense = "Total Expense",
    netWorth = "Net Worth",
    addExpense = "Expense",
    addIncome = "Income",
    wallets = "Wallets",
    calendar = "Calendar",
    emiLoans = "EMI & Loans",
    subscriptions = "Subscriptions",
    bills = "Bills",
    budgets = "Budgets",
    savings = "Savings",
    spendlyAi = "Spendly AI",
    autoTrack = "Auto-Track",
    splitExpense = "Split Bill",
    debts = "Lend & Borrow",
    recentTransactions = "Recent Transactions",
    viewAll = "View All",
    quickActions = "Quick Actions"
)

private val BengaliStrings = SpendlyLocalizedStrings(
    navHome = "হোম",
    navFinance = "ফিন্যান্স",
    navReports = "রিপোর্ট",
    navProfile = "প্রোফাইল",
    totalBalance = "মোট ব্যালেন্স",
    totalIncome = "মোট আয়",
    totalExpense = "মোট ব্যয়",
    netWorth = "নিট সম্পদ",
    addExpense = "ব্যয়",
    addIncome = "আয়",
    wallets = "ওয়ালেট",
    calendar = "ক্যালেন্ডার",
    emiLoans = "ইএমআই ও ঋণ",
    subscriptions = "সাবস্ক্রিপশন",
    bills = "বিল ও পেমেন্ট",
    budgets = "বাজেট",
    savings = "সঞ্চয়",
    spendlyAi = "স্পেন্ডলি এআই",
    autoTrack = "অটো-ট্র্যাক",
    splitExpense = "বিল ভাগ",
    debts = "লেনদেন ও ধার",
    recentTransactions = "সাম্প্রতিক লেনদেন",
    viewAll = "সব দেখুন",
    quickActions = "দ্রুত অ্যাকশন"
)

val LocalSpendlyStrings = staticCompositionLocalOf { EnglishStrings }

fun stringsForLanguage(language: AppLanguage): SpendlyLocalizedStrings =
    when (language) {
        AppLanguage.ENGLISH -> EnglishStrings
        AppLanguage.BENGALI -> BengaliStrings
    }
