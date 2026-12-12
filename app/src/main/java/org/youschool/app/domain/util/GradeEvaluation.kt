package org.youschool.app.domain.util

object GradeEvaluation {

    /**
     * Parses a numeric score from a grade display value (`"5"`, `"4,5"`, `"5-"`, `"4+"`, `"0"`).
     * Returns `null` for non-numeric marks (`"!"`, `"зч"`, `"Зач"`, `"нз"`, `"Н"`, `"Б"`, `"П"`, `"ОСВ"`, `"н/а"`, etc.).
     */
    fun parseNumericValue(rawMark: String?): Double? {
        val trimmed = rawMark?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when (trimmed.lowercase()) {
            "5-", "5 -" -> 4.8
            "4+", "4 +" -> 4.3
            "4-", "4 -" -> 3.8
            "3+", "3 +" -> 3.3
            "3-", "3 -" -> 2.8
            "2+", "2 +" -> 2.3
            else -> trimmed.replace(',', '.').toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 }
        }
    }

    /**
     * Returns `true` only when the mark is a valid numeric grade with positive weight.
     * Non-numeric marks (`"!"`, `"зч"`, `"Н"`, etc.) always return `false`, even if a stale
     * cache stored a non-zero [numericValue]. Numeric `"0"` returns `true`.
     */
    fun isEvaluableForAverage(value: String, numericValue: Double, weight: Double): Boolean {
        if (!weight.isFinite() || weight <= 0.0) return false
        val parsed = parseNumericValue(value) ?: return false
        return parsed >= 0.0
    }

    fun effectiveNumericValue(value: String, numericValue: Double): Double {
        return parseNumericValue(value) ?: numericValue
    }
}
