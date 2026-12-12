package org.youschool.app.domain.util

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.youschool.app.core.network.dto.PartDto
import org.youschool.app.domain.model.Grade
import org.youschool.app.domain.model.LessonWorkPart
import kotlin.math.abs

object LessonWorkPartMatcher {

    /**
     * Parses eSchool `mrkWt` which can be either a JSON number (e.g. `1.25`)
     * or an object like `{"source": "1.0", "parsedValue": 1}`.
     */
    fun parseWeight(raw: JsonElement?): Double? {
        return when (raw) {
            is JsonPrimitive -> {
                raw.doubleOrNull ?: raw.content.replace(',', '.').toDoubleOrNull()
            }
            is JsonObject -> {
                val parsed = raw["parsedValue"] as? JsonPrimitive
                val source = raw["source"] as? JsonPrimitive
                parsed?.doubleOrNull
                    ?: parsed?.content?.replace(',', '.')?.toDoubleOrNull()
                    ?: source?.doubleOrNull
                    ?: source?.content?.replace(',', '.')?.toDoubleOrNull()
            }
            else -> null
        }
    }

    fun extractWorkParts(parts: List<PartDto>): List<LessonWorkPart> {
        return parts.mapNotNull { part ->
            val category = part.cat?.trim().orEmpty()
            if (category.equals("DZ", ignoreCase = true)) {
                return@mapNotNull null
            }
            val name = part.name?.trim().orEmpty()
            val weight = parseWeight(part.mrkWt)
            if (name.isEmpty() || weight == null || weight <= 0.0) {
                return@mapNotNull null
            }
            LessonWorkPart(
                partId = part.id ?: 0L,
                category = category,
                name = name,
                weight = weight,
                colorHex = part.color?.trim()?.takeIf { it.isNotEmpty() }
            )
        }
    }

    /**
     * Matches planned work columns 1-to-1 with already posted grades and returns
     * only the columns that do not have a corresponding grade yet.
     */
    fun resolvePendingParts(
        allParts: List<LessonWorkPart>,
        grades: List<Grade>
    ): List<LessonWorkPart> {
        val visibleParts = allParts.filterNot { it.category.equals("DZ", ignoreCase = true) }
        if (visibleParts.isEmpty() || grades.isEmpty()) return visibleParts

        val unmatchedPartIndices = visibleParts.indices.toMutableSet()
        val unmatchedGradeIndices = grades.indices.toMutableSet()

        fun normalize(text: String): String = text.trim().lowercase()

        // Pass 1: exact name + weight match
        for (pIdx in visibleParts.indices) {
            val part = visibleParts[pIdx]
            val pName = normalize(part.name)
            val matchGIdx = unmatchedGradeIndices.firstOrNull { gIdx ->
                val grade = grades[gIdx]
                normalize(grade.typeName) == pName && abs(grade.weight - part.weight) < 0.001
            }
            if (matchGIdx != null) {
                unmatchedPartIndices.remove(pIdx)
                unmatchedGradeIndices.remove(matchGIdx)
            }
        }

        // Pass 2: name match regardless of weight
        for (pIdx in unmatchedPartIndices.toList()) {
            val part = visibleParts[pIdx]
            val pName = normalize(part.name)
            val matchGIdx = unmatchedGradeIndices.firstOrNull { gIdx ->
                normalize(grades[gIdx].typeName) == pName
            }
            if (matchGIdx != null) {
                unmatchedPartIndices.remove(pIdx)
                unmatchedGradeIndices.remove(matchGIdx)
            }
        }

        // Pass 3: weight match when grade has blank typeName
        for (pIdx in unmatchedPartIndices.toList()) {
            val part = visibleParts[pIdx]
            val matchGIdx = unmatchedGradeIndices.firstOrNull { gIdx ->
                val grade = grades[gIdx]
                grade.typeName.isBlank() && abs(grade.weight - part.weight) < 0.001
            }
            if (matchGIdx != null) {
                unmatchedPartIndices.remove(pIdx)
                unmatchedGradeIndices.remove(matchGIdx)
            }
        }

        return visibleParts.filterIndexed { index, _ -> index in unmatchedPartIndices }
    }
}
