package com.android_ca3.lostandfoundv2.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import com.android_ca3.lostandfoundv2.data.model.TimetableItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object ReminderScheduler {

    const val CHANNEL_ID = "findly_timetable_channel"
    private const val CHANNEL_NAME = "Class & Belongings Reminders"
    private const val CHANNEL_DESC = "Notifies you when classes start and end so you never leave your belongings behind."
    private const val PREFS_NAME = "findly_timetable_prefs"
    private const val KEY_CACHE = "cached_timetable_items"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300, 150, 400)
                enableLights(true)
                lightColor = android.graphics.Color.parseColor("#E0246E")
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    /**
     * Schedule both Start and End alarms for a TimetableItem if enabled and active.
     */
    fun scheduleItem(context: Context, item: TimetableItem) {
        if (!item.isActive) {
            cancelItem(context, item)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // 1. Class Start Reminder
        if (item.notifyOnStart) {
            scheduleWeeklyAlarm(
                context = context,
                itemId = item.id,
                subject = item.subject,
                classroom = item.classroom,
                belongings = ArrayList(item.belongings),
                dayOfWeek = item.dayOfWeek,
                hour = item.startHour,
                minute = item.startMinute,
                triggerType = ClassReminderReceiver.TYPE_START
            )
        } else {
            cancelSpecificAlarm(context, item.id, ClassReminderReceiver.TYPE_START)
        }

        // 2. Class End Reminder (Collect Items)
        if (item.notifyOnEnd) {
            scheduleWeeklyAlarm(
                context = context,
                itemId = item.id,
                subject = item.subject,
                classroom = item.classroom,
                belongings = ArrayList(item.belongings),
                dayOfWeek = item.dayOfWeek,
                hour = item.endHour,
                minute = item.endMinute,
                triggerType = ClassReminderReceiver.TYPE_END
            )
        } else {
            cancelSpecificAlarm(context, item.id, ClassReminderReceiver.TYPE_END)
        }
    }

    /**
     * Cancels alarms for a TimetableItem.
     */
    fun cancelItem(context: Context, item: TimetableItem) {
        cancelSpecificAlarm(context, item.id, ClassReminderReceiver.TYPE_START)
        cancelSpecificAlarm(context, item.id, ClassReminderReceiver.TYPE_END)
    }

    /**
     * Schedules a single weekly alarm at the given dayOfWeek, hour, minute.
     */
    fun scheduleWeeklyAlarm(
        context: Context,
        itemId: String,
        subject: String,
        classroom: String,
        belongings: ArrayList<String>,
        dayOfWeek: Int,
        hour: Int,
        minute: Int,
        triggerType: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = calculateNextTriggerMillis(dayOfWeek, hour, minute)

        val intent = Intent(context, ClassReminderReceiver::class.java).apply {
            putExtra(ClassReminderReceiver.EXTRA_ITEM_ID, itemId)
            putExtra(ClassReminderReceiver.EXTRA_SUBJECT, subject)
            putExtra(ClassReminderReceiver.EXTRA_CLASSROOM, classroom)
            putStringArrayListExtra(ClassReminderReceiver.EXTRA_BELONGINGS, belongings)
            putExtra(ClassReminderReceiver.EXTRA_TRIGGER_TYPE, triggerType)
            putExtra(ClassReminderReceiver.EXTRA_DAY_OF_WEEK, dayOfWeek)
            putExtra(ClassReminderReceiver.EXTRA_HOUR, hour)
            putExtra(ClassReminderReceiver.EXTRA_MINUTE, minute)
        }

        val requestCode = getRequestCode(itemId, triggerType)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    } else {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    }
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } catch (_: Exception) { }
        }
    }

    private fun cancelSpecificAlarm(context: Context, itemId: String, triggerType: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ClassReminderReceiver::class.java)
        val requestCode = getRequestCode(itemId, triggerType)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    /**
     * Compute next wall clock millis for a given day-of-week and time.
     */
    fun calculateNextTriggerMillis(dayOfWeek: Int, hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If the calculated time is before right now, schedule for next week
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    private fun getRequestCode(itemId: String, triggerType: String): Int {
        val hash = (itemId.hashCode() and 0x7FFFFFFF)
        val typeOffset = if (triggerType == ClassReminderReceiver.TYPE_START) 1 else 2
        return (hash % 100000) * 10 + typeOffset
    }

    /**
     * Immediate Test Notification for verification.
     */
    fun triggerTestNotification(
        context: Context,
        subject: String = "Operating Systems Lab",
        classroom: String = "Lab 4",
        belongings: List<String> = listOf("Bag", "Water Bottle", "Books", "Keys", "Laptop")
    ) {
        val intent = Intent(context, ClassReminderReceiver::class.java).apply {
            putExtra(ClassReminderReceiver.EXTRA_ITEM_ID, "test_demo_id")
            putExtra(ClassReminderReceiver.EXTRA_SUBJECT, subject)
            putExtra(ClassReminderReceiver.EXTRA_CLASSROOM, classroom)
            putStringArrayListExtra(ClassReminderReceiver.EXTRA_BELONGINGS, ArrayList(belongings))
            putExtra(ClassReminderReceiver.EXTRA_TRIGGER_TYPE, ClassReminderReceiver.TYPE_TEST)
        }
        context.sendBroadcast(intent)
    }

    /**
     * Schedule a delayed test alert (e.g. 5 seconds from now).
     */
    fun scheduleDelayedDemoAlert(context: Context, delaySeconds: Int = 5) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerTime = System.currentTimeMillis() + (delaySeconds * 1000L)

        val intent = Intent(context, ClassReminderReceiver::class.java).apply {
            putExtra(ClassReminderReceiver.EXTRA_ITEM_ID, "test_demo_5s")
            putExtra(ClassReminderReceiver.EXTRA_SUBJECT, "Computer Networks")
            putExtra(ClassReminderReceiver.EXTRA_CLASSROOM, "Room 304")
            putStringArrayListExtra(
                ClassReminderReceiver.EXTRA_BELONGINGS,
                arrayListOf("Bag", "Water Bottle", "Notebooks", "Keys", "ID Card")
            )
            putExtra(ClassReminderReceiver.EXTRA_TRIGGER_TYPE, ClassReminderReceiver.TYPE_END)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            99999,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        } catch (_: Exception) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        }
    }

    // ---------- Local Cache for Boot Rescheduling ----------

    fun saveItemsToLocalCache(context: Context, items: List<TimetableItem>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("userId", item.userId)
                put("subject", item.subject)
                put("classroom", item.classroom)
                put("dayOfWeek", item.dayOfWeek)
                put("startHour", item.startHour)
                put("startMinute", item.startMinute)
                put("endHour", item.endHour)
                put("endMinute", item.endMinute)
                put("belongings", JSONArray(item.belongings))
                put("notifyOnEnd", item.notifyOnEnd)
                put("notifyOnStart", item.notifyOnStart)
                put("isActive", item.isActive)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CACHE, array.toString()).apply()
    }

    fun loadItemsFromLocalCache(context: Context): List<TimetableItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CACHE, null) ?: return emptyList()
        val list = mutableListOf<TimetableItem>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val belongingsArray = obj.optJSONArray("belongings") ?: JSONArray()
                val belongingsList = mutableListOf<String>()
                for (j in 0 until belongingsArray.length()) {
                    belongingsList.add(belongingsArray.getString(j))
                }
                list.add(
                    TimetableItem(
                        id = obj.optString("id"),
                        userId = obj.optString("userId"),
                        subject = obj.optString("subject"),
                        classroom = obj.optString("classroom"),
                        dayOfWeek = obj.optInt("dayOfWeek", 2),
                        startHour = obj.optInt("startHour", 9),
                        startMinute = obj.optInt("startMinute", 0),
                        endHour = obj.optInt("endHour", 10),
                        endMinute = obj.optInt("endMinute", 0),
                        belongings = belongingsList,
                        notifyOnEnd = obj.optBoolean("notifyOnEnd", true),
                        notifyOnStart = obj.optBoolean("notifyOnStart", true),
                        isActive = obj.optBoolean("isActive", true)
                    )
                )
            }
        } catch (_: Exception) { }
        return list
    }

    fun rescheduleAllFromCache(context: Context) {
        val cached = loadItemsFromLocalCache(context)
        for (item in cached) {
            scheduleItem(context, item)
        }
    }
}
