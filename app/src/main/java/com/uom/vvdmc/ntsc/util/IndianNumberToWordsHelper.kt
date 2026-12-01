package com.uom.vvdmc.ntsc.util

import java.util.Locale

object IndianNumberToWordsHelper {

    private val units = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun convertToWords(amount: Double): String {
        val longVal = amount.toLong()
        val paise = Math.round((amount - longVal) * 100)

        if (longVal == 0L && paise == 0L) {
            return "Rupees Zero Only"
        }

        val words = convertIndianNumber(longVal)
        val rupeesPart = if (words.isNotBlank()) "Rupees $words" else "Rupees"

        return if (paise > 0) {
            val paiseWords = convertIndianNumber(paise)
            "$rupeesPart and $paiseWords Paise Only"
        } else {
            "$rupeesPart Only"
        }
    }

    private fun convertIndianNumber(num: Long): String {
        if (num == 0L) return ""

        val sb = StringBuilder()

        val crores = num / 10000000L
        var rem = num % 10000000L

        val lakhs = rem / 100000L
        rem %= 100000L

        val thousands = rem / 1000L
        rem %= 1000L

        val hundreds = rem / 100L
        rem %= 100L

        if (crores > 0) {
            sb.append(convertThreeDigits(crores)).append(" Crore ")
        }
        if (lakhs > 0) {
            sb.append(convertThreeDigits(lakhs)).append(" Lakh ")
        }
        if (thousands > 0) {
            sb.append(convertThreeDigits(thousands)).append(" Thousand ")
        }
        if (hundreds > 0) {
            sb.append(convertThreeDigits(hundreds)).append(" Hundred ")
        }
        if (rem > 0) {
            if (sb.isNotEmpty() && !sb.endsWith("and ")) {
                sb.append("and ")
            }
            sb.append(convertTwoDigits(rem))
        }

        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    private fun convertThreeDigits(num: Long): String {
        val hundreds = num / 100
        val rem = num % 100
        val sb = StringBuilder()
        if (hundreds > 0) {
            sb.append(units[hundreds.toInt()]).append(" Hundred ")
        }
        if (rem > 0) {
            sb.append(convertTwoDigits(rem))
        }
        return sb.toString().trim()
    }

    private fun convertTwoDigits(num: Long): String {
        val n = num.toInt()
        return when {
            n < 20 -> units[n]
            else -> {
                val t = n / 10
                val u = n % 10
                if (u > 0) "${tens[t]} ${units[u]}" else tens[t]
            }
        }
    }
}
