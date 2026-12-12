package org.youschool.app.domain.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.youschool.app.core.network.dto.PartDto
import org.youschool.app.domain.model.Grade
import org.youschool.app.domain.model.LessonWorkPart

class LessonWorkPartMatcherTest {

    private fun makeGrade(
        typeName: String,
        weight: Double,
        value: String = "5"
    ) = Grade(
        id = "$typeName-$weight-$value",
        lessonId = 100L,
        subjectName = "Физика",
        value = value,
        numericValue = value.toDoubleOrNull() ?: 0.0,
        weight = weight,
        date = "2026-12-09",
        typeName = typeName,
        teacherName = "Учитель"
    )

    @Test
    fun extractWorkPartsSupportsNumberAndObjectWeightsAndExcludesHomework() {
        val objectWeight = Json.parseToJsonElement("""{"source":"1.0","parsedValue":1}""")
        val parts = listOf(
            PartDto(id = 1, cat = "GR", name = " Самостоятельная ", mrkWt = JsonPrimitive(1.25)),
            PartDto(id = 2, cat = "RK", name = "Опрос", mrkWt = objectWeight),
            PartDto(id = 3, cat = "DZ", name = "   ", mrkWt = JsonPrimitive(0.5)),
            PartDto(id = 4, cat = "DZ", name = "Дом. задание", mrkWt = JsonPrimitive(0.5)),
            PartDto(id = 5, cat = "GR", name = "Практическая", mrkWt = JsonPrimitive(0.0)),
            PartDto(id = 6, cat = "GR", name = "Тест", mrkWt = null)
        )

        val extracted = LessonWorkPartMatcher.extractWorkParts(parts)
        assertEquals(2, extracted.size)
        assertEquals("Самостоятельная", extracted[0].name)
        assertEquals(1.25, extracted[0].weight, 0.0001)
        assertEquals("Опрос", extracted[1].name)
        assertEquals(1.0, extracted[1].weight, 0.0001)
    }

    @Test
    fun resolvePendingPartsMatchesOneToOneAndExcludesHomework() {
        val dz = LessonWorkPart(1L, "DZ", "Дом. задание", 0.5)
        val quiz = LessonWorkPart(2L, "RK", "Опрос", 1.0)
        val testWork = LessonWorkPart(3L, "KR", "Зачет по теме", 1.75)

        val pending = LessonWorkPartMatcher.resolvePendingParts(
            allParts = listOf(dz, quiz, testWork),
            grades = listOf(makeGrade(typeName = "Опрос", weight = 1.0))
        )

        assertEquals(listOf(testWork), pending)
    }

    @Test
    fun resolvePendingPartsHandlesDuplicateColumnsOneToOne() {
        val quiz1 = LessonWorkPart(1L, "RK", "Опрос", 1.0)
        val quiz2 = LessonWorkPart(2L, "RK", "Опрос", 1.0)

        // Only one grade posted for two identical columns -> one column remains pending
        val oneLeft = LessonWorkPartMatcher.resolvePendingParts(
            allParts = listOf(quiz1, quiz2),
            grades = listOf(makeGrade(typeName = "Опрос", weight = 1.0, value = "4"))
        )
        assertEquals(1, oneLeft.size)
        assertEquals(2L, oneLeft.first().partId)

        // Both grades posted -> none pending
        val noneLeft = LessonWorkPartMatcher.resolvePendingParts(
            allParts = listOf(quiz1, quiz2),
            grades = listOf(
                makeGrade(typeName = "Опрос", weight = 1.0, value = "4"),
                makeGrade(typeName = "Опрос", weight = 1.0, value = "4")
            )
        )
        assertEquals(emptyList<LessonWorkPart>(), noneLeft)
    }

    @Test
    fun weightBadgeColorFollowsGradientBoundsAndContrast() {
        val start = androidx.compose.ui.graphics.Color(0xFF00ACC1)
        val end = androidx.compose.ui.graphics.Color(0xFF6A1B9A)
        val lightStart = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
        val settings = org.youschool.app.ui.theme.ThemeSettings(
            weightGradientSettings = org.youschool.app.ui.theme.WeightGradientSettings(
                startColor = start,
                endColor = end
            )
        )

        val (minBg, _) = org.youschool.app.ui.theme.GradeColorCalculator.calculateWeightBadgeColor(0.2, settings)
        val (maxBg, maxText) = org.youschool.app.ui.theme.GradeColorCalculator.calculateWeightBadgeColor(3.0, settings)
        assertEquals(start.red, minBg.red, 0.001f)
        assertEquals(start.green, minBg.green, 0.001f)
        assertEquals(start.blue, minBg.blue, 0.001f)
        assertEquals(end.red, maxBg.red, 0.001f)
        assertEquals(end.green, maxBg.green, 0.001f)
        assertEquals(end.blue, maxBg.blue, 0.001f)
        assertEquals(androidx.compose.ui.graphics.Color.White, maxText)

        val lightSettings = settings.copy(
            weightGradientSettings = settings.weightGradientSettings.copy(startColor = lightStart)
        )
        val (_, lightText) = org.youschool.app.ui.theme.GradeColorCalculator.calculateWeightBadgeColor(0.2, lightSettings)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF1C1B1F), lightText)
    }
}
