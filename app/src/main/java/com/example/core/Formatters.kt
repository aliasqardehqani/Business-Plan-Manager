package com.example.core

import com.google.firebase.Timestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

fun String.toPersianDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            sb.append(persianDigits[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun String.toEnglishDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
            in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun sanitizeDecimalInput(raw: String): String {
    val cleaned = raw.toEnglishDigits()
        .replace(",", "")
        .replace(" ", "")
        .trim()
    if (cleaned.isEmpty()) return "0"
    return try {
        val bd = BigDecimal(cleaned).max(BigDecimal.ZERO)
        bd.stripTrailingZeros().toPlainString().let {
            if (it == "-0") "0" else it
        }
    } catch (_: Exception) {
        "0"
    }
}

fun parseDecimalSafe(text: String?): BigDecimal {
    if (text.isNullOrBlank()) return BigDecimal.ZERO
    return try {
        BigDecimal(text.toEnglishDigits().replace(",", "").trim())
            .max(BigDecimal.ZERO)
    } catch (_: Exception) {
        BigDecimal.ZERO
    }
}

fun formatCurrencyPersian(amount: BigDecimal, currency: String = "تومان"): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val formatter = DecimalFormat("#,##0.##", symbols)
    val scaled = amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
    val formatted = formatter.format(if (scaled.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else scaled)
    return "${formatted.toPersianDigits()} $currency"
}

fun formatNumberPersian(value: Long): String {
    val symbols = DecimalFormatSymbols(Locale.US)
    val formatter = DecimalFormat("#,##0", symbols)
    return formatter.format(value).toPersianDigits()
}

fun formatRelativeTimePersian(timestamp: Timestamp?): String {
    val ts = timestamp ?: return "هم‌اکنون"
    val diffSec = ((System.currentTimeMillis() - ts.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "لحظاتی پیش"
        diffSec < 3600 -> "${(diffSec / 60).toString().toPersianDigits()} دقیقه پیش"
        diffSec < 86400 -> "${(diffSec / 3600).toString().toPersianDigits()} ساعت پیش"
        diffSec < 604800 -> "${(diffSec / 86400).toString().toPersianDigits()} روز پیش"
        else -> "${(diffSec / 604800).toString().toPersianDigits()} هفته پیش"
    }
}
