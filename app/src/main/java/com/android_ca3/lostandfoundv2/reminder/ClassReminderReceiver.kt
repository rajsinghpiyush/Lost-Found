package com.android_ca3.lostandfoundv2.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.android_ca3.lostandfoundv2.MainActivity
import com.android_ca3.lostandfoundv2.R

class ClassReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "Class"
        val classroom = intent.getStringExtra(EXTRA_CLASSROOM) ?: ""
        val belongings = intent.getStringArrayListExtra(EXTRA_BELONGINGS) ?: arrayListOf("Bag", "Bottle", "Books", "Keys")
        val triggerType = intent.getStringExtra(EXTRA_TRIGGER_TYPE) ?: TYPE_END
        val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: ""
        val dayOfWeek = intent.getIntExtra(EXTRA_DAY_OF_WEEK, -1)
        val hour = intent.getIntExtra(EXTRA_HOUR, -1)
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1)

        ReminderScheduler.createNotificationChannel(context)

        // Check POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!permissionGranted) return
        }

        // Tap opens MainActivity
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_SCREEN", "TIMETABLE")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (System.currentTimeMillis() % 10000).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val belongingsText = belongings.joinToString(", ")
        val locationText = if (classroom.isNotBlank()) " in $classroom" else ""

        val (title, body, subtext) = when (triggerType) {
            TYPE_START -> Triple(
                "📚 Class Starting: $subject",
                "Heading to $subject$locationText? Don't forget your: $belongingsText!",
                "Class Starting • Findly"
            )
            TYPE_TEST -> Triple(
                "🔔 [Test Reminder] Collect Belongings!",
                "Class ended$locationText! Please check and collect your: $belongingsText before leaving!",
                "Belongings Alert • Findly"
            )
            else -> Triple(
                "🔔 Class Ended: $subject!",
                "Pack up! Collect your belongings: $belongingsText before leaving$locationText!",
                "Belongings Alert • Findly"
            )
        }

        val notificationId = (subject.hashCode() + triggerType.hashCode() + (System.currentTimeMillis() % 1000)).toInt()

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.findlylogo)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(subtext)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setColor(Color.parseColor("#E0246E")) // Findly brand pink
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 300, 150, 300, 150, 400))
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
        }

        // Reschedule for next week if recurring class alarm
        if (dayOfWeek in 1..7 && hour in 0..23 && minute in 0..59 && itemId.isNotBlank()) {
            ReminderScheduler.scheduleWeeklyAlarm(
                context = context,
                itemId = itemId,
                subject = subject,
                classroom = classroom,
                belongings = belongings,
                dayOfWeek = dayOfWeek,
                hour = hour,
                minute = minute,
                triggerType = triggerType
            )
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_CLASSROOM = "extra_classroom"
        const val EXTRA_BELONGINGS = "extra_belongings"
        const val EXTRA_TRIGGER_TYPE = "extra_trigger_type"
        const val EXTRA_DAY_OF_WEEK = "extra_day_of_week"
        const val EXTRA_HOUR = "extra_hour"
        const val EXTRA_MINUTE = "extra_minute"

        const val TYPE_START = "START"
        const val TYPE_END = "END"
        const val TYPE_TEST = "TEST"
    }
}
