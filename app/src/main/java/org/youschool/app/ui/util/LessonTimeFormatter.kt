package org.youschool.app.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object LessonTimeFormatter {

    fun formatRingStartTime(
        date1Millis: Long?,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String? {
        if (date1Millis == null || date1Millis < 0L) return null
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        return sdf.format(Date(date1Millis))
    }

    fun extractStartTime(
        dateMillis: Long? = null,
        isOdod: Int = 0,
        numInDay: Int = 1,
        ringStartTime: String? = null,
        startRaw: String? = null,
        timeRaw: String? = null,
        bellRaw: String? = null,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String? {
        if (!ringStartTime.isNullOrBlank()) return ringStartTime
        extractTimeHHmm(startRaw)?.let { return it }
        extractTimeHHmm(bellRaw)?.let { return it }
        extractTimeHHmm(timeRaw)?.let { return it }

        // Only extracurriculars (isODOD != 0 or numInDay <= 0) carry real start timestamps in `date`.
        if (isOdod != 0 || numInDay <= 0) {
            return extractNonMidnightFromMillis(dateMillis, timeZone)
        }
        return null
    }

    private fun extractNonMidnightFromMillis(
        dateMillis: Long?,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String? {
        if (dateMillis == null || dateMillis <= 0L) return null
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = dateMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        if (hour == 0 && minute == 0) return null
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun extractTimeHHmm(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()

        val candidate = if (trimmed.contains("T")) {
            trimmed.substringAfter("T")
        } else {
            trimmed
        }

        val timeRegex = Regex("""(?:\D|^)(\d{1,2}):(\d{2})(?::\d{2})?(?:\D|$)""")
        val match = timeRegex.find(candidate)
        if (match != null) {
            val (h, m) = match.destructured
            val hour = h.toIntOrNull() ?: return null
            val minute = m.toIntOrNull() ?: return null
            if (hour in 0..23 && minute in 0..59) {
                return String.format(Locale.US, "%02d:%02d", hour, minute)
            }
        }

        val epoch = trimmed.toLongOrNull()
        if (epoch != null && epoch > 100000000000L) {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            return sdf.format(Date(epoch))
        }

        return null
    }
}
