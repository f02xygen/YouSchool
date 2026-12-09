package org.youschool.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.youschool.app.ui.util.LessonTimeFormatter
import java.util.Calendar
import java.util.TimeZone

class LessonTimeFormatterTest {

    @Test
    fun `formats ring date1 millis in target timezone`() {
        val msk = TimeZone.getTimeZone("Europe/Moscow")
        // 18900000 ms = 05:15 UTC = 08:15 MSK
        assertEquals("08:15", LessonTimeFormatter.formatRingStartTime(18900000L, msk))
        // 22500000 ms = 06:15 UTC = 09:15 MSK
        assertEquals("09:15", LessonTimeFormatter.formatRingStartTime(22500000L, msk))
        // 25800000 ms = 07:10 UTC = 10:10 MSK
        assertEquals("10:10", LessonTimeFormatter.formatRingStartTime(25800000L, msk))
    }

    @Test
    fun `prefers ringStartTime for regular lessons and ignores midnight dateMillis`() {
        val msk = TimeZone.getTimeZone("Europe/Moscow")
        val midnightMsk = Calendar.getInstance(msk).apply {
            set(2026, Calendar.DECEMBER, 9, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals(
            "09:15",
            LessonTimeFormatter.extractStartTime(
                dateMillis = midnightMsk,
                isOdod = 0,
                numInDay = 1,
                ringStartTime = "09:15",
                timeZone = msk
            )
        )

        assertNull(
            LessonTimeFormatter.extractStartTime(
                dateMillis = midnightMsk,
                isOdod = 0,
                numInDay = 1,
                ringStartTime = null,
                timeZone = msk
            )
        )
    }

    @Test
    fun `extracts start time for extracurriculars from dateMillis`() {
        val msk = TimeZone.getTimeZone("Europe/Moscow")
        // 1796707800000 = 2026-12-08T05:30:00Z = 08:30 MSK
        assertEquals(
            "08:30",
            LessonTimeFormatter.extractStartTime(
                dateMillis = 1796707800000L,
                isOdod = 2,
                numInDay = -1,
                timeZone = msk
            )
        )
    }

    @Test
    fun `extracts start time from explicit start or range`() {
        assertEquals("08:30", LessonTimeFormatter.extractStartTime(startRaw = "8:30"))
        assertEquals("08:30", LessonTimeFormatter.extractStartTime(startRaw = "2026-12-09T08:30:00"))
        assertEquals("09:25", LessonTimeFormatter.extractStartTime(timeRaw = "09:25 - 10:10"))
        assertEquals("10:20", LessonTimeFormatter.extractStartTime(bellRaw = "10:20–11:05"))
    }
}
