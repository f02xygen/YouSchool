package org.youschool.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.youschool.app.core.update.AppUpdateChecker

class AppUpdateCheckerTest {

    @Test
    fun `formatReleaseNotes strips markdown noise and keeps clean bullets`() {
        val raw = """
            ## What's Changed
            - **Расписание**: время начала уроков
            * `ДЗ`: загрузка нескольких фото сразу

            **Full Changelog**: https://github.com/f02xygen/YouSchool/compare/v0.3.11...v0.3.12
        """.trimIndent()

        val formatted = AppUpdateChecker.formatReleaseNotes(raw)
        assertEquals(
            "What's Changed\n• Расписание: время начала уроков\n• ДЗ: загрузка нескольких фото сразу",
            formatted
        )
    }

    @Test
    fun `version comparison detects newer releases`() {
        assertTrue(AppUpdateChecker.isNewerVersion("0.3.11", "v0.3.12"))
        assertFalse(AppUpdateChecker.isNewerVersion("0.3.11", "v0.3.11"))
    }
}
