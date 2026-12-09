package org.youschool.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.youschool.app.core.database.entities.GradeEntity
import org.youschool.app.core.notification.NotificationHelper

class NotificationFormattingTest {

    private fun grade(
        subject: String,
        markVal: String,
        workType: String = "",
        weight: Double = 2.0,
        lessonDate: String = "2026-12-09"
    ) = GradeEntity(
        id = 1L,
        lessonId = 10L,
        unitId = 20L,
        subject = subject,
        weight = weight,
        markVal = markVal,
        markNum = markVal.toDoubleOrNull() ?: 0.0,
        markDate = "2026-12-09",
        lessonDate = lessonDate,
        workType = workType,
        teacherFio = "Иванова И.И."
    )

    @Test
    fun `single grade puts mark and subject first without extra weight or date`() {
        val content = NotificationHelper.formatNewGradesNotification(
            listOf(grade(subject = "Алгебра", markVal = "5", workType = "Контрольная работа"))
        )

        assertEquals("5 • Алгебра", content.title)
        assertEquals("Контрольная работа", content.summaryText)
    }

    @Test
    fun `multiple grades put mark and subject first in summary and lines`() {
        val content = NotificationHelper.formatNewGradesNotification(
            listOf(
                grade(subject = "Алгебра", markVal = "5", workType = "Ответ на уроке"),
                grade(subject = "Физика", markVal = "4", workType = "Лабораторная работа")
            )
        )

        assertEquals("Новые оценки (2)", content.title)
        assertEquals("5 Алгебра, 4 Физика", content.summaryText)
        assertEquals(listOf("5 • Алгебра", "4 • Физика"), content.lines)
    }
}
