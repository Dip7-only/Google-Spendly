package com.example.domain.util

import com.example.domain.model.AutoTrackSource
import com.example.domain.model.Category
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PendingAutoTransaction
import com.example.domain.model.PendingTxStatus
import com.example.domain.model.TransactionType
import java.security.MessageDigest
import kotlin.math.roundToLong

data class ParsedMessageResult(
    val type: TransactionType,
    val amountMinor: Long,
    val merchantName: String,
    val paymentMethod: PaymentMethod,
    val suggestedCategoryId: Long?,
    val confidenceScore: Float,
    val redactedText: String,
    val dedupHash: String
)

/**
 * Privacy-first deterministic parser for Bank SMS & Payment App notifications.
 * Strictly blocks OTPs, UPI PINs, MPINs, CVVs, passwords, and login verification messages.
 */
object TransactionMessageParser {

    private val blockedSecurityKeywords = listOf(
        "otp", "one time password", "one-time password", "verification code",
        "upi pin", "mpin", "m-pin", "tpin", "cvv", "password", "passcode",
        "login code", "auth code", "security code", "secret code", "do not share"
    )

    private val promotionalBlockKeywords = listOf(
        "pre-approved", "pre approved", "loan offer", "credit limit increase",
        "win upto", "win up to", "cashback offer", "flat 50%", "apply now",
        "get instant loan", "emi available", "congratulations! you are eligible"
    )

    private val debitKeywords = listOf(
        "debited", "spent", "paid", "sent to", "payment of", "deducted",
        "withdrawn", "purchase", "txn of", "charged", "transferred to",
        "cash out", "send money", "bill payment", "auto-debited"
    )

    private val creditKeywords = listOf(
        "credited", "received", "deposited", "salary", "refund", "cashback credited",
        "cash in", "money received", "added to your", "reversed"
    )

    private val amountRegex = Regex(
        pattern = """(?i)(?:rs\.?|inr|₹|bdt|tk\.?|৳|usd|\$|eur|€|gbp|£|aed)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|bdt|tk\.?|usd)""",
        option = RegexOption.IGNORE_CASE
    )

    private val merchantRegexes = listOf(
        Regex("""(?i)(?:at|to|towards|for|merchant|vpa|upi/)\s+([A-Za-z0-9&._\-\s]{2,36}?)(?=\s+(?:on|via|ref|utr|avl|bal|using|from|upi|if|not|\.)|$)"""),
        Regex("""(?i)(?:from)\s+([A-Za-z0-9&._\-\s]{2,36}?)(?=\s+(?:on|via|ref|utr|avl|bal|to|into|\.)|$)"""),
        Regex("""(?i)info:\s*([A-Za-z0-9&._/\-\s]{2,36})""")
    )

    fun isSecuritySensitiveMessage(rawText: String): Boolean {
        val lower = rawText.lowercase()
        return blockedSecurityKeywords.any { lower.contains(it) }
    }

    fun redactSensitiveTokens(rawText: String): String {
        var text = rawText.trim()
        // Mask long digit sequences (account numbers, card digits, reference numbers >= 6 digits)
        text = text.replace(Regex("""\b\d{6,}\b"""), "••••••")
        text = text.replace(Regex("""(?i)(a/c|acct|account|card)\s*(?:no\.?|ending|xx|x+)?\s*[xX*]*\d{3,6}"""), "$1 ••••")
        return text.take(220)
    }

    fun parseMessage(
        sender: String,
        rawText: String,
        categories: List<Category>,
        epochDay: Long = DateUtils.todayEpochDay()
    ): ParsedMessageResult? {
        val trimmed = rawText.trim()
        if (trimmed.length < 8) return null

        // CRITICAL SECURITY GATE: Never parse or store OTP/PIN/password messages
        if (isSecuritySensitiveMessage(trimmed)) return null

        val lower = trimmed.lowercase()
        if (promotionalBlockKeywords.any { lower.contains(it) }) return null

        val hasDebit = debitKeywords.any { lower.contains(it) }
        val hasCredit = creditKeywords.any { lower.contains(it) }
        if (!hasDebit && !hasCredit) return null

        // Extract amount
        val amountMatch = amountRegex.find(trimmed) ?: return null
        val numericStr = (amountMatch.groupValues[1].ifBlank { amountMatch.groupValues[2] })
            .replace(",", "")
            .trim()
        val parsedDouble = numericStr.toDoubleOrNull() ?: return null
        if (parsedDouble <= 0.0 || parsedDouble > 100_000_000.0) return null
        val amountMinor = (parsedDouble * 100.0).roundToLong()

        // Determine transaction type
        val type = when {
            hasCredit && !hasDebit -> TransactionType.INCOME
            hasDebit && !hasCredit -> TransactionType.EXPENSE
            // Both words present (e.g. "debited from A/c, credited to merchant UPI")
            lower.indexOf("debited").let { d -> d >= 0 && (lower.indexOf("credited") < 0 || d < lower.indexOf("credited")) } ->
                TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }

        // Extract merchant
        var merchant = ""
        for (regex in merchantRegexes) {
            val found = regex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank() && found.length >= 2) {
                merchant = found.replace(Regex("""\s+"""), " ").trimEnd('.', ',', '-', ':')
                break
            }
        }
        if (merchant.isBlank()) {
            merchant = sender.takeIf { it.isNotBlank() && it.length <= 28 } ?: if (type == TransactionType.INCOME) "Bank Credit" else "Bank Debit"
        }

        // Detect payment method
        val paymentMethod = detectPaymentMethod("$sender $lower")

        // Suggest category locally
        val suggestedCategoryId = suggestCategoryId("$merchant $lower", type, categories)

        // Confidence score
        var confidence = 0.55f
        if (hasDebit.xor(hasCredit)) confidence += 0.15f
        if (merchant.isNotBlank() && merchant != sender) confidence += 0.15f
        if (paymentMethod != PaymentMethod.OTHER) confidence += 0.10f
        if (lower.contains("upi") || lower.contains("a/c") || lower.contains("bank") || lower.contains("card") || lower.contains("bkash") || lower.contains("nagad")) {
            confidence += 0.05f
        }
        confidence = confidence.coerceIn(0.40f, 0.98f)

        val redacted = redactSensitiveTokens(trimmed)
        val dedupHash = computeHash("$epochDay|${type.name}|$amountMinor|${merchant.lowercase()}|${paymentMethod.name}")

        return ParsedMessageResult(
            type = type,
            amountMinor = amountMinor,
            merchantName = merchant.take(48),
            paymentMethod = paymentMethod,
            suggestedCategoryId = suggestedCategoryId,
            confidenceScore = confidence,
            redactedText = redacted,
            dedupHash = dedupHash
        )
    }

    fun toPendingTransaction(
        parsed: ParsedMessageResult,
        source: AutoTrackSource,
        sender: String,
        defaultWalletId: Long?,
        epochDay: Long = DateUtils.todayEpochDay()
    ): PendingAutoTransaction = PendingAutoTransaction(
        source = source,
        rawSender = sender.take(40),
        rawTextRedacted = parsed.redactedText,
        detectedType = parsed.type,
        amountMinor = parsed.amountMinor,
        merchantName = parsed.merchantName,
        suggestedCategoryId = parsed.suggestedCategoryId,
        suggestedPaymentMethod = parsed.paymentMethod,
        suggestedWalletId = defaultWalletId,
        dateEpochDay = epochDay,
        confidenceScore = parsed.confidenceScore,
        dedupHash = parsed.dedupHash,
        status = PendingTxStatus.PENDING
    )

    private fun detectPaymentMethod(text: String): PaymentMethod {
        val l = text.lowercase()
        return when {
            l.contains("gpay") || l.contains("google pay") || l.contains("tez") -> PaymentMethod.GOOGLE_PAY
            l.contains("phonepe") -> PaymentMethod.PHONEPE
            l.contains("paytm") -> PaymentMethod.PAYTM
            l.contains("credit card") || l.contains("cc ") -> PaymentMethod.CREDIT_CARD
            l.contains("debit card") || l.contains("atm") || l.contains("pos ") -> PaymentMethod.DEBIT_CARD
            l.contains("upi") || l.contains("vpa") || l.contains("bhim") -> PaymentMethod.GOOGLE_PAY
            l.contains("neft") || l.contains("imps") || l.contains("rtgs") || l.contains("bank") || l.contains("a/c") -> PaymentMethod.BANK_TRANSFER
            l.contains("cash") -> PaymentMethod.CASH
            else -> PaymentMethod.OTHER
        }
    }

    private fun suggestCategoryId(text: String, type: TransactionType, categories: List<Category>): Long? {
        val l = text.lowercase()
        val typed = categories.filter { it.type == type }
        val map = listOf(
            listOf("zomato", "swiggy", "food", "restaurant", "cafe", "coffee", "blinkit", "zepto", "bigbasket", "grocery", "dmart", "bakery", "খাবার", "বাজার") to "Food",
            listOf("uber", "ola", "rapido", "metro", "irctc", "petrol", "diesel", "fuel", "shell", "hpcl", "bpcl", "toll", "fastag", "bus", "auto") to "Transport",
            listOf("amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "shopping", "mall", "store", "mart") to "Shopping",
            listOf("apollo", "pharmeasy", "1mg", "medplus", "hospital", "clinic", "pharmacy", "doctor", "diagnostic") to "Health",
            listOf("electricity", "bescom", "tata power", "adani", "jio", "airtel", "vi ", "bsnl", "broadband", "act ", "wifi", "rent", "gas", "water", "bill", "recharge", "dth") to "Bills",
            listOf("netflix", "spotify", "hotstar", "prime", "youtube", "bookmyshow", "pvr", "inox", "cinema", "game") to "Entertainment",
            listOf("school", "college", "tuition", "udemy", "coursera", "byju", "university", "fees", "book") to "Education",
            listOf("indigo", "air india", "makemytrip", "goibibo", "oyo", "airbnb", "hotel", "flight") to "Travel",
            listOf("salary", "payroll", "wages", "stipend", "বেতন") to "Salary",
            listOf("freelance", "upwork", "fiverr", "client") to "Freelance",
            listOf("dividend", "interest", "mutual fund", "zerodha", "groww", "sip") to "Investment"
        )
        for ((keywords, catName) in map) {
            if (keywords.any { l.contains(it) }) {
                typed.firstOrNull { it.name.equals(catName, ignoreCase = true) }?.let { return it.id }
            }
        }
        return typed.firstOrNull { it.name.contains("Other", ignoreCase = true) }?.id ?: typed.firstOrNull()?.id
    }

    private fun computeHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
