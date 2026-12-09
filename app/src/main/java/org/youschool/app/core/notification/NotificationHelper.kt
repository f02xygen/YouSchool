package org.youschool.app.core.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.youschool.app.MainActivity
import org.youschool.app.R
import org.youschool.app.core.database.entities.GradeEntity

object NotificationHelper {

    const val CHANNEL_ID = "grades_channel"
    private const val CHANNEL_NAME = "Новые оценки"
    private const val NOTIFICATION_ID = 2001
    const val HOMEWORK_CHANNEL_ID = "homework_reminders"
    private const val HOMEWORK_NOTIFICATION_ID = 2002

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления о выставлении новых оценок в электронном журнале"
                enableVibration(true)
                setShowBadge(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
            manager.createNotificationChannel(NotificationChannel(
                HOMEWORK_CHANNEL_ID, "Напоминания о ДЗ", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Тихое напоминание о невыполненных заданиях на сегодня"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            })
        }
    }

    fun showHomeworkReminder(context: Context, count: Int): Boolean {
        if (count <= 0 || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        createNotificationChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(HOMEWORK_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "homework")
        }
        val pending = PendingIntent.getActivity(context, 1002, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return try {
            NotificationManagerCompat.from(context).notify(HOMEWORK_NOTIFICATION_ID,
                NotificationCompat.Builder(context, HOMEWORK_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setContentTitle("Домашние задания на сегодня")
                    .setContentText("Невыполненных заданий: $count. Откройте список, когда будет удобно.")
                    .setContentIntent(pending).setAutoCancel(true).setSilent(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW).build())
            true
        } catch (e: SecurityException) { false }
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        NotificationManagerCompat.from(context).cancel(HOMEWORK_NOTIFICATION_ID)
    }

    fun showNewGradesNotification(context: Context, newGrades: List<GradeEntity>) {
        if (newGrades.isEmpty()) return

        // On Android 13+, check POST_NOTIFICATIONS runtime permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        createNotificationChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "grades")
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        val content = formatNewGradesNotification(newGrades)

        if (newGrades.size == 1) {
            builder.setContentTitle(content.title)
            if (content.summaryText.isNotBlank()) {
                builder.setContentText(content.summaryText)
            }
        } else {
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(content.title)

            content.lines.forEach { line ->
                inbox.addLine(line)
            }

            builder.setContentTitle(content.title)
                .setContentText(content.summaryText)
                .setStyle(inbox)
        }

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
        } catch (e: SecurityException) {
            // Permission revoked concurrently
        }
    }

    internal data class GradeNotificationContent(
        val title: String,
        val summaryText: String,
        val lines: List<String> = emptyList()
    )

    internal fun formatNewGradesNotification(newGrades: List<GradeEntity>): GradeNotificationContent {
        if (newGrades.size == 1) {
            val grade = newGrades.first()
            return GradeNotificationContent(
                title = "${grade.markVal} • ${grade.subject}",
                summaryText = grade.workType.trim()
            )
        }

        val title = "Новые оценки (${newGrades.size})"
        val summaryText = newGrades.take(3).joinToString(", ") { "${it.markVal} ${it.subject}" }
        val lines = newGrades.map { "${it.markVal} • ${it.subject}" }
        return GradeNotificationContent(
            title = title,
            summaryText = summaryText,
            lines = lines
        )
    }
}
