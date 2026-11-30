package com.example.domain.util

import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.ParsedCsvRow
import com.example.domain.model.PaymentMethod
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import java.time.YearMonth
import kotlin.math.roundToInt
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvProcessor {

    private val dateFormats = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    )

    fun exportTransactionsToCsv(transactions: List<TransactionWithDetails>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount,Category,PaymentMethod,FamilyMember,Note,ImportHash")
        transactions.forEach { item ->
            val tx = item.transaction
            val dateStr = LocalDate.ofEpochDay(tx.dateEpochDay).toString()
            val amountStr = MoneyFormatter.formatEditableAmount(tx.amountMinor)
            val category = escapeCsv(item.category?.name ?: "Other")
            val method = escapeCsv(tx.paymentMethod.displayName)
            val member = escapeCsv(item.member?.name ?: "Me")
            val note = escapeCsv(tx.note)
            val hash = escapeCsv(tx.importHash ?: computeFingerprint(tx.dateEpochDay, tx.type, tx.amountMinor, tx.paymentMethod, tx.note))
            sb.appendLine("$dateStr,${tx.type.name},$amountStr,$category,$method,$member,$note,$hash")
        }
        return sb.toString()
    }

    fun exportIncomeTransactionsToCsv(transactions: List<TransactionWithDetails>): String =
        exportTransactionsToCsv(transactions.filter { it.transaction.type == TransactionType.INCOME })

    fun exportExpenseTransactionsToCsv(transactions: List<TransactionWithDetails>): String =
        exportTransactionsToCsv(transactions.filter { it.transaction.type == TransactionType.EXPENSE })

    fun exportCategoriesToCsv(
        categories: List<Category>,
        transactions: List<TransactionWithDetails>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("CategoryId,Name,Type,DefaultOrCustom,TransactionCount,TotalAmount")
        val grouped = transactions.groupBy { it.transaction.categoryId }
        categories.forEach { cat ->
            val catTxs = grouped[cat.id].orEmpty()
            val totalMinor = catTxs.sumOf { it.transaction.amountMinor }
            val origin = if (cat.isDefault) "Default" else "Custom"
            sb.appendLine(
                "${cat.id},${escapeCsv(cat.name)},${cat.type.name},$origin,${catTxs.size},${MoneyFormatter.formatEditableAmount(totalMinor)}"
            )
        }
        return sb.toString()
    }

    fun exportBudgetsToCsv(
        budgets: List<Budget>,
        categories: List<Category>,
        transactions: List<TransactionWithDetails>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Month,Scope,CategoryName,LimitAmount,SpentAmount,RemainingAmount,UtilizationPercent")
        val categoryMap = categories.associateBy { it.id }
        budgets.sortedWith(compareByDescending<Budget> { it.monthKey }.thenBy { it.categoryId ?: -1L })
            .forEach { budget ->
                val ym = runCatching { YearMonth.parse(budget.monthKey) }.getOrNull()
                val spentMinor = if (ym != null) {
                    val (start, end) = DateUtils.monthRange(ym)
                    transactions
                        .asSequence()
                        .filter { it.transaction.type == TransactionType.EXPENSE }
                        .filter { it.transaction.dateEpochDay in start..end }
                        .filter { budget.categoryId == null || it.transaction.categoryId == budget.categoryId }
                        .sumOf { it.transaction.amountMinor }
                } else {
                    0L
                }
                val remainingMinor = budget.limitMinor - spentMinor
                val utilization = if (budget.limitMinor > 0L) {
                    ((spentMinor.toDouble() / budget.limitMinor.toDouble()) * 100.0).roundToInt()
                } else {
                    0
                }
                val scope = if (budget.categoryId == null) "Overall Monthly" else "Category"
                val catName = budget.categoryId?.let { categoryMap[it]?.name ?: "Category #$it" } ?: "All Expenses"
                sb.appendLine(
                    "${escapeCsv(budget.monthKey)},$scope,${escapeCsv(catName)}," +
                        "${MoneyFormatter.formatEditableAmount(budget.limitMinor)}," +
                        "${MoneyFormatter.formatEditableAmount(spentMinor)}," +
                        "${MoneyFormatter.formatEditableAmount(remainingMinor)},$utilization%"
                )
            }
        return sb.toString()
    }

    fun parseCsvStatement(
        rawCsv: String,
        categories: List<Category>,
        existingHashes: Set<String>
    ): List<ParsedCsvRow> {
        val lines = parseRfc4180Lines(rawCsv).filter { row -> row.any { it.isNotBlank() } }
        if (lines.size < 2) return emptyList()

        val header = lines.first().map { it.trim().lowercase(Locale.ENGLISH) }
        val dateIdx = findColumn(header, listOf("date", "txn date", "transaction date", "value date", "time"))
        val descIdx = findColumn(header, listOf("note", "description", "narration", "particulars", "details", "remarks", "merchant", "title"))
        val amountIdx = findColumn(header, listOf("amount", "amt", "value", "transaction amount"))
        val debitIdx = findColumn(header, listOf("debit", "withdrawal", "dr", "paid"))
        val creditIdx = findColumn(header, listOf("credit", "deposit", "cr", "received"))
        val typeIdx = findColumn(header, listOf("type", "txn type", "dr/cr"))
        val methodIdx = findColumn(header, listOf("paymentmethod", "payment method", "mode", "channel", "method"))
        val categoryIdx = findColumn(header, listOf("category", "cat"))
        val hashIdx = findColumn(header, listOf("importhash", "hash", "reference", "ref no", "utr"))

        val defaultExpenseCat = categories.firstOrNull { it.type == TransactionType.EXPENSE && it.name.equals("Other", true) }
            ?: categories.firstOrNull { it.type == TransactionType.EXPENSE }
        val defaultIncomeCat = categories.firstOrNull { it.type == TransactionType.INCOME && it.name.equals("Other Income", true) }
            ?: categories.firstOrNull { it.type == TransactionType.INCOME }

        val results = mutableListOf<ParsedCsvRow>()
        val seenInFile = mutableSetOf<String>()

        for (i in 1 until lines.size) {
            val cols = lines[i]
            val rawDate = dateIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val epochDay = parseDateOrNull(rawDate) ?: continue

            val description = descIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()

            var type = TransactionType.EXPENSE
            var amountMinor: Long? = null

            val rawDebit = debitIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val rawCredit = creditIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val rawAmount = amountIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val rawType = typeIdx?.let { cols.getOrNull(it) }?.trim()?.lowercase(Locale.ENGLISH).orEmpty()

            if (rawDebit.isNotEmpty() || rawCredit.isNotEmpty()) {
                val dr = MoneyFormatter.parseToMinorUnits(rawDebit.removePrefix("-"))
                val cr = MoneyFormatter.parseToMinorUnits(rawCredit.removePrefix("+"))
                if (cr != null && cr > 0L) {
                    type = TransactionType.INCOME
                    amountMinor = cr
                } else if (dr != null && dr > 0L) {
                    type = TransactionType.EXPENSE
                    amountMinor = dr
                }
            }

            if (amountMinor == null && rawAmount.isNotEmpty()) {
                val signedNegative = rawAmount.startsWith("-")
                val parsed = MoneyFormatter.parseToMinorUnits(rawAmount.removePrefix("-").removePrefix("+"))
                if (parsed != null && parsed > 0L) {
                    amountMinor = parsed
                    type = when {
                        rawType.contains("income") || rawType.contains("credit") || rawType == "cr" -> TransactionType.INCOME
                        rawType.contains("expense") || rawType.contains("debit") || rawType == "dr" -> TransactionType.EXPENSE
                        signedNegative -> TransactionType.EXPENSE
                        rawAmount.startsWith("+") -> TransactionType.INCOME
                        else -> TransactionType.EXPENSE
                    }
                }
            }

            val validAmount = amountMinor ?: continue
            val method = methodIdx?.let { cols.getOrNull(it) }?.let { PaymentMethod.fromString(it) }
                ?: guessPaymentMethod(description)

            val explicitCatName = categoryIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val matchedCategory = if (explicitCatName.isNotEmpty()) {
                categories.firstOrNull { it.type == type && it.name.equals(explicitCatName, ignoreCase = true) }
            } else null

            val suggestedCategory = matchedCategory ?: suggestCategory(description, type, categories)
                ?: if (type == TransactionType.INCOME) defaultIncomeCat else defaultExpenseCat

            val categoryId = suggestedCategory?.id ?: continue

            val rawExternalHash = hashIdx?.let { cols.getOrNull(it) }?.trim().orEmpty()
            val fingerprint = if (rawExternalHash.isNotEmpty() && rawExternalHash.length >= 16) {
                rawExternalHash
            } else {
                computeFingerprint(epochDay, type, validAmount, method, description)
            }

            val isDup = existingHashes.contains(fingerprint) || !seenInFile.add(fingerprint)
            results += ParsedCsvRow(
                rowIndex = i,
                dateEpochDay = epochDay,
                description = description.ifBlank { suggestedCategory.name },
                amountMinor = validAmount,
                type = type,
                suggestedCategoryId = categoryId,
                paymentMethod = method,
                importHash = fingerprint,
                isDuplicate = isDup,
                selected = !isDup
            )
        }
        return results
    }

    fun computeFingerprint(
        epochDay: Long,
        type: TransactionType,
        amountMinor: Long,
        paymentMethod: PaymentMethod,
        note: String
    ): String {
        val normalized = "$epochDay|${type.name}|$amountMinor|${paymentMethod.name}|${note.trim().lowercase(Locale.ENGLISH)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun guessPaymentMethod(text: String): PaymentMethod {
        val lower = text.lowercase(Locale.ENGLISH)
        return when {
            "gpay" in lower || "google pay" in lower -> PaymentMethod.GOOGLE_PAY
            "phonepe" in lower -> PaymentMethod.PHONEPE
            "paytm" in lower -> PaymentMethod.PAYTM
            "credit" in lower -> PaymentMethod.CREDIT_CARD
            "debit" in lower || "atm" in lower -> PaymentMethod.DEBIT_CARD
            "neft" in lower || "imps" in lower || "rtgs" in lower || "bank" in lower -> PaymentMethod.BANK_TRANSFER
            "cash" in lower -> PaymentMethod.CASH
            else -> PaymentMethod.OTHER
        }
    }

    private fun suggestCategory(
        description: String,
        type: TransactionType,
        categories: List<Category>
    ): Category? {
        val lower = description.lowercase(Locale.ENGLISH)
        val pool = categories.filter { it.type == type }
        val keywordMap = if (type == TransactionType.EXPENSE) {
            listOf(
                "Food" to listOf("swiggy", "zomato", "food", "restaurant", "cafe", "coffee", "grocery", "grocer", "milk", "dinner", "lunch"),
                "Transport" to listOf("uber", "ola", "rapido", "metro", "fuel", "petrol", "diesel", "bus", "train", "cab", "auto"),
                "Shopping" to listOf("amazon", "flipkart", "myntra", "mall", "store", "shop", "cloth", "shoe"),
                "Bills" to listOf("electricity", "water", "gas", "internet", "wifi", "jio", "airtel", "recharge", "rent", "bill"),
                "Health" to listOf("pharmacy", "apollo", "med", "doctor", "hospital", "clinic", "health"),
                "Education" to listOf("book", "course", "udemy", "school", "tuition", "college", "exam"),
                "Entertainment" to listOf("netflix", "spotify", "movie", "cinema", "pvr", "prime", "game"),
                "Travel" to listOf("flight", "hotel", "makemytrip", "airbnb", "irctc", "trip"),
                "Family" to listOf("family", "gift", "kids", "parent", "home")
            )
        } else {
            listOf(
                "Salary" to listOf("salary", "payroll", "stipend"),
                "Freelance" to listOf("freelance", "consulting", "invoice"),
                "Investment" to listOf("dividend", "interest", "mutual", "stock"),
                "Business" to listOf("business", "sales", "client")
            )
        }
        for ((catName, keywords) in keywordMap) {
            if (keywords.any { it in lower }) {
                pool.firstOrNull { it.name.equals(catName, ignoreCase = true) }?.let { return it }
            }
        }
        return null
    }

    private fun parseDateOrNull(raw: String): Long? {
        val candidate = raw.substringBefore("T").substringBefore(" ").trim()
        for (fmt in dateFormats) {
            runCatching { return LocalDate.parse(candidate, fmt).toEpochDay() }
        }
        // Try full string in case of spaces in "dd MMM yyyy"
        for (fmt in dateFormats) {
            runCatching { return LocalDate.parse(raw.trim(), fmt).toEpochDay() }
        }
        return null
    }

    private fun findColumn(headers: List<String>, candidates: List<String>): Int? {
        for (cand in candidates) {
            val exact = headers.indexOfFirst { it == cand }
            if (exact >= 0) return exact
        }
        for (cand in candidates) {
            val partial = headers.indexOfFirst { it.contains(cand) }
            if (partial >= 0) return partial
        }
        return null
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    fun parseRfc4180Lines(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        val text = input.removePrefix("\uFEFF")

        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        currentField.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> currentField.append(c)
                }
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
