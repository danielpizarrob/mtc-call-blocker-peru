package com.danielpizarro.mtccallblocker.data

/**
 * Pure utility for normalizing Peruvian incoming phone numbers before rule evaluation.
 */
object NumberNormalizer {

    /**
     * Cleans formatting characters and strips Peru's country code (+51 / 0051 / 51)
     * without mutilating local numbers (such as Puno 51xxxxxx 8-digit fixed lines
     * or short emergency numbers).
     */
    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""

        val trimmed = raw.trim()
        val hasLeadingPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return ""

        return when {
            hasLeadingPlus && digitsOnly.startsWith("51") && digitsOnly.length > 2 -> {
                digitsOnly.substring(2)
            }
            digitsOnly.startsWith("0051") && digitsOnly.length > 4 -> {
                digitsOnly.substring(4)
            }
            // Strip bare '51' country prefix only when the remaining subscriber number
            // is at least 7 digits (e.g. 51987654321 -> 987654321, 5114445566 -> 14445566).
            // This preserves 8-digit Puno landlines like 51351234 (remaining would be 6).
            digitsOnly.startsWith("51") && digitsOnly.length - 2 >= 7 -> {
                digitsOnly.substring(2)
            }
            else -> digitsOnly
        }
    }
}
