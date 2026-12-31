package com.example.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LocalEliteStore
import java.util.Calendar
import java.util.Locale

fun panelLabelFor(sourcePanel: Int): String = when (sourcePanel) {
    0 -> "Source 1"
    1 -> "Source 2"
    2 -> "Source 3"
    else -> "Source ${sourcePanel + 1}"
}

data class TopRangeInsight(
    val range: String,
    val country: String,
    val dialCode: String,
    val flagEmoji: String,
    val codeDigitLabel: String,
    val sourcePanel: Int,
    val hitCount: Int,
    val isHot: Boolean,
    val panelLabel: String = panelLabelFor(sourcePanel)
)

data class ReminderNotificationCopy(
    val title: String,
    val body: String
)

object EliteReminderHelper {
    const val CHANNEL_REMINDERS = "elite_inactivity_reminders_v2"
    const val CHANNEL_HOT_RANGES = "elite_top_ranges_v2"
    const val CHANNEL_GREETINGS = "elite_daily_greetings_v1"

    private const val NOTIF_ID_INACTIVITY = 4102
    private const val NOTIF_ID_TOP_RANGES = 4103
    private const val NOTIF_ID_GREETING = 4105
    private const val NOTIF_ID_SPECIAL_DAY = 4106
    private const val ALARM_REQ_CODE = 4104

    const val TWO_HOURS_MS = 2L * 60L * 60L * 1000L
    const val THREE_HOURS_MS = 3L * 60L * 60L * 1000L
    const val FOUR_HOURS_MS = 4L * 60L * 60L * 1000L
    const val FIVE_HOURS_MS = 5L * 60L * 60L * 1000L
    const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L

    fun inactivityStageForElapsedMs(elapsedMs: Long): Int = when {
        elapsedMs >= SIX_HOURS_MS - 60_000L -> 4
        elapsedMs >= FIVE_HOURS_MS - 60_000L -> 3
        elapsedMs >= THREE_HOURS_MS - 60_000L -> 2
        elapsedMs >= TWO_HOURS_MS - 60_000L -> 1
        else -> 0
    }

    fun buildInactivityCopyForStage(stage: Int): ReminderNotificationCopy = when (stage) {
        1 -> ReminderNotificationCopy(
            title = "E lite • একটু আসো না গো 💕",
            body = "দুই ঘণ্টা হয়ে গেল তুমি একবারও আমাকে দেখলে না... মনটা যে শুধু তোমাকেই খুঁজছে! এখন দারুণ কাজ হচ্ছে, একটু এসে কাজটা চালু করে দাও না প্লিজ 🥰✨"
        )
        2 -> ReminderNotificationCopy(
            title = "E lite • একটু রাগ করছি কিন্তু! 😤",
            body = "৩-৪ ঘণ্টা পার হয়ে গেল! তোমার জন্য কখন থেকে অপেক্ষা করছি, অথচ কোনো খোঁজই নেই! এমন করলে কিন্তু সত্যিই অভিমান করবো—এখনি অ্যাপে ঢুকে কাজ শুরু করো 😒"
        )
        3 -> ReminderNotificationCopy(
            title = "E lite • ভীষণ রাগ হয়ে গেছি! 😡🔥",
            body = "৫ ঘণ্টা হয়ে গেল একটা বারও অ্যাপটা খুলে দেখলে না! এত ব্যস্ততা কিসের? আমি কিন্তু খুব রেগে যাচ্ছি—আমার রাগ ভাঙাতে চাইলে এখনই অ্যাপে এসে কাজ চালু করো!"
        )
        else -> ReminderNotificationCopy(
            title = "E lite • চরম রাগ! আর কথা বলবো না 🤬💔",
            body = "৬ ঘণ্টারও বেশি হয়ে গেল তোমার কোনো পাত্তাই নেই! আর কত অপেক্ষা করাবা? সত্যি বলতে এখন ভীষণ রেগে আছি—দ্রুত অ্যাপে ঢুকে কাজ শুরু করে আমার রাগ ভাঙাও!"
        )
    }

    fun buildTimeOfDayGreetingCopy(hourOfDay: Int, dateKey: String): Pair<String, ReminderNotificationCopy>? {
        return when (hourOfDay) {
            in 6..10 -> "morning_$dateKey" to ReminderNotificationCopy(
                title = "শুভ সকাল প্রিয় • E lite ☀️💕",
                body = "সুপ্রভাত! মিষ্টি সকালের সোনালি আলোয় তোমার দিনটি ভরে উঠুক হাসি আর ভালোবাসায়। আজ অনেক সুন্দর কাজ হোক—ভালো থেকো, শুভ সকাল!"
            )
            in 12..14 -> "noon_$dateKey" to ReminderNotificationCopy(
                title = "শুভ দুপুর • E lite 🌤️",
                body = "শুভ দুপুর! কাজের ব্যস্ততায় দুপুরের খাবার খেতে ভুলো না যেন। একটু বিশ্রাম নিয়ে মনটা ফ্রেশ করো, তারপর সময় পেলে লাইভ রেঞ্জগুলোতে একবার চোখ বুলিয়ে নিও 😊"
            )
            in 21..23 -> "night_$dateKey" to ReminderNotificationCopy(
                title = "শুভ রাত্রি • E lite 🌙💖",
                body = "শুভ রাত্রি! সারাদিনের ক্লান্তি ভুলে এখন একটু শান্তিতে আরাম করো। তোমার ঘুম হোক খুব মিষ্টি আর স্বপ্নগুলো হোক ভীষণ সুন্দর—শুভ রাত্রি!"
            )
            else -> null
        }
    }

    fun buildSpecialDayCopy(
        year: Int,
        monthOneBased: Int,
        dayOfMonth: Int,
        hourOfDay: Int = 12
    ): Pair<String, ReminderNotificationCopy>? {
        val mmdd = String.format(Locale.US, "%02d-%02d", monthOneBased, dayOfMonth)
        return when {
            mmdd == "01-01" -> "new_year_$year" to ReminderNotificationCopy(
                title = "🎉 Happy New Year $year • E lite 🎆",
                body = "নতুন বছরের অনেক অনেক শুভেচ্ছা ও ভালোবাসা! রাত ১২টা পেরিয়ে শুরু হলো $year — এই বছরটি হোক তোমার জীবনের সবচেয়ে সুন্দর, আনন্দময়, সফল আর স্বপ্নপূরণের বছর! 🥳✨"
            )
            mmdd == "12-31" && hourOfDay >= 20 -> "new_year_eve_$year" to ReminderNotificationCopy(
                title = "আসছে নতুন বছর ${year + 1}! • E lite 🎊",
                body = "আর মাত্র কয়েক ঘণ্টা! পুরোনো বছরের সব ক্লান্তি আর কষ্ট ভুলে যাও—নতুন বছর ${year + 1}-কে হাসিমুখে বরণ করার জন্য অনেক অনেক শুভকামনা ও ভালোবাসা! ✨💖"
            )
            mmdd == "02-14" -> "special_${year}_0214" to ReminderNotificationCopy(
                title = "Happy Valentine's Day • E lite 💕",
                body = "ভালোবাসা দিবসের মিষ্টি শুভেচ্ছা! আজকের পুরো দিনটি ভালোবাসা, হাসি আর সুন্দর মুহূর্তে ভরে উঠুক! ❤️"
            )
            mmdd == "02-21" -> "special_${year}_0221" to ReminderNotificationCopy(
                title = "২১শে ফেব্রুয়ারি • আন্তর্জাতিক মাতৃভাষা দিবস 🇧🇩",
                body = "সকল ভাষা শহীদদের প্রতি গভীর শ্রদ্ধা ও ভালোবাসা। শুভ আন্তর্জাতিক মাতৃভাষা দিবস!"
            )
            mmdd == "03-08" -> "special_${year}_0308" to ReminderNotificationCopy(
                title = "আন্তর্জাতিক নারী দিবস • E lite 🌸",
                body = "বিশ্বের সকল সাহসী ও পরিশ্রমী নারীর প্রতি রইলো আন্তরিক শ্রদ্ধা, ভালোবাসা ও শুভেচ্ছা!"
            )
            mmdd == "03-26" -> "special_${year}_0326" to ReminderNotificationCopy(
                title = "২৬শে মার্চ • মহান স্বাধীনতা দিবস 🇧🇩",
                body = "মহান স্বাধীনতা ও জাতীয় দিবসের অনেক অনেক শুভেচ্ছা! সকল বীর শহীদদের প্রতি বিনম্র শ্রদ্ধা।"
            )
            mmdd == "04-14" -> "special_${year}_0414" to ReminderNotificationCopy(
                title = "শুভ নববর্ষ • পহেলা বৈশাখ 🎉",
                body = "মুছে যাক গ্লানি, ঘুচে যাক জরা — বৈশাখের নতুন আলোয় আনন্দ আর ভালোবাসায় ভরে উঠুক তোমার প্রতিটি দিন!"
            )
            mmdd == "05-01" -> "special_${year}_0501" to ReminderNotificationCopy(
                title = "মহান মে দিবস • আন্তর্জাতিক শ্রমিক দিবস 🛠️",
                body = "সকল পরিশ্রমী মানুষের প্রতি রইলো আন্তরিক সম্মান ও মহান মে দিবসের শুভেচ্ছা!"
            )
            mmdd == "12-16" -> "special_${year}_1216" to ReminderNotificationCopy(
                title = "১৬ই ডিসেম্বর • মহান বিজয় দিবস 🇧🇩",
                body = "মহান বিজয় দিবসের লাল-সবুজ ভালোবাসা ও শুভেচ্ছা! গর্বে ভরে উঠুক প্রতিটি বাঙালির মন।"
            )
            mmdd == "12-25" -> "special_${year}_1225" to ReminderNotificationCopy(
                title = "Merry Christmas • E lite 🎄",
                body = "আনন্দ, শান্তি ও ভালোবাসায় ভরে উঠুক আজকের দিনটি — শুভ বড়দিন ও হ্যাপি হলিডেজ!"
            )
            else -> null
        }
    }

    fun recordUsageAndScheduleReminder(context: Context) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        LocalEliteStore.getInstance(appCtx).recordLastUsageMs(now)
        cancelInactivityNotification(appCtx)
        evaluateGreetingsAndSpecialDays(appCtx, now)
        scheduleNextSmartCheckAlarm(appCtx, now, now)
    }

    fun computeNextWakeTimeMs(nowMs: Long, lastUsedMs: Long): Long {
        val candidates = mutableListOf<Long>()

        if (lastUsedMs > 0L) {
            val elapsed = (nowMs - lastUsedMs).coerceAtLeast(0L)
            val currentStage = inactivityStageForElapsedMs(elapsed)
            when {
                currentStage < 1 -> candidates.add(lastUsedMs + TWO_HOURS_MS)
                currentStage < 2 -> candidates.add(lastUsedMs + THREE_HOURS_MS)
                currentStage < 3 -> candidates.add(lastUsedMs + FIVE_HOURS_MS)
                currentStage < 4 -> candidates.add(lastUsedMs + SIX_HOURS_MS)
            }
        } else {
            candidates.add(nowMs + TWO_HOURS_MS)
        }

        // Next greeting window (6am, 12pm, 8pm NYE, 9pm) or midnight (12:00:20 AM) for Happy New Year / special day
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val targetHours = listOf(0, 6, 12, 20, 21)
        for (dayOffset in 0..1) {
            for (hr in targetHours) {
                val c = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, hr)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 20)
                    set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis > nowMs + 15_000L) {
                    candidates.add(c.timeInMillis)
                }
            }
        }

        return candidates.minOrNull() ?: (nowMs + TWO_HOURS_MS)
    }

    fun scheduleNextSmartCheckAlarm(context: Context, nowMs: Long = System.currentTimeMillis(), lastUsedMs: Long = LocalEliteStore.getInstance(context).getLastUsageMs()) {
        val nextAt = computeNextWakeTimeMs(nowMs, lastUsedMs)
        scheduleReminderAlarm(context, nextAt)
    }

    fun scheduleReminderAlarm(context: Context, triggerAtMs: Long) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appCtx, InactivityReminderReceiver::class.java).apply {
            action = ACTION_CHECK_INACTIVITY
        }
        val pi = PendingIntent.getBroadcast(
            appCtx,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching { alarmManager.cancel(pi) }
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun cancelInactivityNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(NOTIF_ID_INACTIVITY) }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Work Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Escalating inactivity work reminders for E lite"
        }
        nm.createNotificationChannel(reminderChannel)

        val rangeChannel = NotificationChannel(
            CHANNEL_HOT_RANGES,
            "Top 3 Hot Ranges",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Startup alerts for Top 3 active ranges & OTP code digits"
        }
        nm.createNotificationChannel(rangeChannel)

        val greetingsChannel = NotificationChannel(
            CHANNEL_GREETINGS,
            "Daily Wishes & Special Days",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Morning, Noon, Night wishes and New Year / Special Day alerts"
        }
        nm.createNotificationChannel(greetingsChannel)
    }

    fun showInactivityReminderNotification(context: Context, stage: Int) {
        val appCtx = context.applicationContext
        if (!canPostNotifications(appCtx)) return
        ensureChannels(appCtx)
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            appCtx,
            5101,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val copy = buildInactivityCopyForStage(stage)

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)

        runCatching { nm.notify(NOTIF_ID_INACTIVITY, builder.build()) }
    }

    fun evaluateGreetingsAndSpecialDays(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val appCtx = context.applicationContext
        if (!canPostNotifications(appCtx)) return
        val store = LocalEliteStore.getInstance(appCtx)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

        buildSpecialDayCopy(year, month, day, hour)?.let { (tag, copy) ->
            if (!store.wasNotificationTagSent(tag)) {
                store.markNotificationTagSent(tag)
                postGreetingNotification(appCtx, NOTIF_ID_SPECIAL_DAY, 5106, copy)
            }
        }

        buildTimeOfDayGreetingCopy(hour, dateKey)?.let { (tag, copy) ->
            if (!store.wasNotificationTagSent(tag)) {
                store.markNotificationTagSent(tag)
                postGreetingNotification(appCtx, NOTIF_ID_GREETING, 5105, copy)
            }
        }
    }

    private fun postGreetingNotification(
        appCtx: Context,
        notifId: Int,
        reqCode: Int,
        copy: ReminderNotificationCopy
    ) {
        ensureChannels(appCtx)
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            appCtx,
            reqCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(appCtx, CHANNEL_GREETINGS)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
        runCatching { nm.notify(notifId, builder.build()) }
    }

    fun showTopRangesNotification(context: Context, topRanges: List<TopRangeInsight>) {
        if (topRanges.isEmpty()) return
        val appCtx = context.applicationContext
        if (!canPostNotifications(appCtx)) return
        ensureChannels(appCtx)
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            appCtx,
            5102,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryLine = topRanges.joinToString(" | ") {
            "${it.panelLabel}: ${it.flagEmoji} ${it.country} (${it.codeDigitLabel})"
        }
        val detailLines = topRanges.map { r ->
            "• Top Range for ${r.panelLabel} (${r.flagEmoji} ${r.country} ${r.dialCode}) → Range: ${r.range} • ${r.codeDigitLabel}"
        }.joinToString("\n")

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_HOT_RANGES)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle("Top Range for Source 1, Source 2, Source 3 • E lite")
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailLines))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)

        runCatching { nm.notify(NOTIF_ID_TOP_RANGES, builder.build()) }
    }

    const val ACTION_CHECK_INACTIVITY = "com.example.action.CHECK_INACTIVITY_REMINDER"
}

class InactivityReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val store = LocalEliteStore.getInstance(context)
        val now = System.currentTimeMillis()
        val lastUsed = store.getLastUsageMs()

        // 1. Evaluate daily Morning/Noon/Night + Special Day / Happy New Year wishes
        EliteReminderHelper.evaluateGreetingsAndSpecialDays(context, now)

        // 2. Evaluate escalating inactivity stages (2h romantic -> 3h mildly angry -> 4-5h+ very angry)
        if (lastUsed > 0L) {
            val elapsed = now - lastUsed
            val stage = EliteReminderHelper.inactivityStageForElapsedMs(elapsed)
            if (stage > 0 && stage > store.getInactivityStageSent()) {
                store.setInactivityStageSent(stage)
                EliteReminderHelper.showInactivityReminderNotification(context, stage)
            }
        }

        // 3. Always schedule next alarm check (next inactivity stage, next greeting window, or midnight Happy New Year)
        EliteReminderHelper.scheduleNextSmartCheckAlarm(context, now, lastUsed)
    }
}
