package com.example.domain.util

import com.example.domain.model.CurrencyOption
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object MoneyFormatter {

    fun format(
        amountMinor: Long,
        currency: CurrencyOption,
        showPlusSign: Boolean = false
    ): String {
        val isNegative = amountMinor < 0
        val absMinor = abs(amountMinor)
        val major = absMinor / 100
        val minor = absMinor % 100

        val formattedMajor = if (currency == CurrencyOption.INR) {
            formatIndianGrouping(major)
        } else {
            val symbols = DecimalFormatSymbols(Locale.US)
            DecimalFormat("#,##0", symbols).format(major)
        }

        val prefix = when {
            isNegative -> "-${currency.symbol}"
            showPlusSign && amountMinor > 0 -> "+${currency.symbol}"
            else -> currency.symbol
        }

        return if (currency == CurrencyOption.JPY || minor == 0L) {
            "$prefix$formattedMajor"
        } else {
            "$prefix$formattedMajor.${minor.toString().padStart(2, '0')}"
        }
    }

    fun formatCompact(amountMinor: Long, currency: CurrencyOption): String {
        val isNegative = amountMinor < 0
        val absMajor = abs(amountMinor) / 100.0
        val sign = if (isNegative) "-" else ""
        return if (currency == CurrencyOption.INR) {
            when {
                absMajor >= 10_000_000 -> String.format(Locale.US, "%s%s%.1fCr", sign, currency.symbol, absMajor / 10_000_000)
                absMajor >= 100_000 -> String.format(Locale.US, "%s%s%.1fL", sign, currency.symbol, absMajor / 100_000)
                absMajor >= 1_000 -> String.format(Locale.US, "%s%s%.1fK", sign, currency.symbol, absMajor / 1_000)
                else -> format(amountMinor, currency)
            }
        } else {
            when {
                absMajor >= 1_000_000 -> String.format(Locale.US, "%s%s%.1fM", sign, currency.symbol, absMajor / 1_000_000)
                absMajor >= 1_000 -> String.format(Locale.US, "%s%s%.1fK", sign, currency.symbol, absMajor / 1_000)
                else -> format(amountMinor, currency)
            }
        }
    }

    fun formatEditableAmount(amountMinor: Long): String {
        val absMinor = abs(amountMinor)
        val major = absMinor / 100
        val minor = absMinor % 100
        return if (minor == 0L) {
            major.toString()
        } else {
            "$major.${minor.toString().padStart(2, '0')}"
        }
    }

    fun parseAmountToMinor(input: String): Long? = parseToMinorUnits(input)

    fun parseToMinorUnits(input: String): Long? {
        val cleaned = input.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("৳", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("¥", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val number = cleaned.toBigDecimalOrNull() ?: return null
        if (number <= java.math.BigDecimal.ZERO) return null
        return try {
            number.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    private fun formatIndianGrouping(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count % 2 == 0 && i != 0) {
                sb.append(',')
            }
        }
        return sb.reverse().toString() + "," + lastThree
    }
}
