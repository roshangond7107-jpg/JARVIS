package com.jarvis.assistant

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.Duration

/** Delivers scheduled, locally generated greetings and NEET learning bites. */
class JarvisIntelligenceNotificationWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val evening = inputData.getString(KEY_SLOT) == SLOT_EVENING
        val content = if (evening) eveningContent() else morningContent()
        createChannel()
        val launchIntent = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
        val pendingIntent = launchIntent?.let { PendingIntent.getActivity(applicationContext, if (evening) 8102 else 8101, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher).setColor(0xFF9F1239.toInt())
            .setContentTitle(content.first).setContentText(content.second)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.third))
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true).setContentIntent(pendingIntent).build()
        return runCatching { NotificationManagerCompat.from(applicationContext).notify(if (evening) 8102 else 8101, notification); Result.success() }.getOrElse { Result.retry() }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "JARVIS Intelligence", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Daily greetings, NEET learning bites and revision nudges"; enableVibration(true) })
        }
    }

    private fun morningContent(): Triple<String, String, String> {
        val greetings = listOf("Good morning. Your next idea is waiting.", "A fresh day, a fresh opportunity to learn.", "Good morning. Let’s make today count.")
        val facts = listOf("BIOLOGY · Mitochondria are the main site of aerobic ATP production in eukaryotic cells.", "PHYSICS · The SI unit of electric charge is the coulomb.", "CHEMISTRY · One mole contains approximately 6.022 × 10²³ specified entities.", "BIOLOGY · Enzymes lower activation energy; they do not change reaction equilibrium.", "PHYSICS · In simple harmonic motion, acceleration is proportional to displacement and directed towards the mean position.")
        val greeting = greetings[java.time.LocalDate.now().dayOfYear % greetings.size]
        val fact = facts[java.time.LocalDate.now().dayOfYear % facts.size]
        return Triple("JARVIS · DAILY BRIEFING", greeting, "$greeting\n\n$fact\n\nTap to open your study assistant.")
    }

    private fun eveningContent(): Triple<String, String, String> {
        val greetings = listOf("Good evening. Take a moment to review what you learned.", "Evening check-in: small revisions build strong recall.", "Your day is not complete until you revisit one key idea.")
        val prompts = listOf("QUICK RECALL · Explain why stomata open and close.", "QUICK RECALL · State Newton’s second law in words and as an equation.", "QUICK RECALL · What is the difference between a sigma bond and a pi bond?", "QUICK RECALL · Why does vapour pressure increase with temperature?", "QUICK RECALL · Define the time period of an oscillation.")
        val index = java.time.LocalDate.now().dayOfYear % prompts.size
        val greeting = greetings[index % greetings.size]
        return Triple("JARVIS · EVENING RECALL", greeting, "$greeting\n\n${prompts[index]}\n\nTry answering from memory, then check your notes.")
    }

    companion object { const val KEY_SLOT = "notification_slot"; const val SLOT_MORNING = "morning"; const val SLOT_EVENING = "evening"; const val CHANNEL_ID = "jarvis_intelligence_v1" }
}

/** Schedules two daily reminders at 08:00 and 20:00 local time. */
object JarvisNotificationScheduler {
    fun schedule(context: Context) { scheduleSlot(context, JarvisIntelligenceNotificationWorker.SLOT_MORNING, 8); scheduleSlot(context, JarvisIntelligenceNotificationWorker.SLOT_EVENING, 20) }
    private fun scheduleSlot(context: Context, slot: String, hour: Int) {
        val now = java.time.LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(0)
        val request = androidx.work.PeriodicWorkRequestBuilder<JarvisIntelligenceNotificationWorker>(24, java.util.concurrent.TimeUnit.HOURS).setInitialDelay(delay, java.util.concurrent.TimeUnit.MILLISECONDS).setInputData(androidx.work.workDataOf(JarvisIntelligenceNotificationWorker.KEY_SLOT to slot)).build()
        androidx.work.WorkManager.getInstance(context).enqueueUniquePeriodicWork("jarvis_intelligence_$slot", androidx.work.ExistingPeriodicWorkPolicy.UPDATE, request)
    }
    fun cancel(context: Context) { androidx.work.WorkManager.getInstance(context).cancelUniqueWork("jarvis_intelligence_morning"); androidx.work.WorkManager.getInstance(context).cancelUniqueWork("jarvis_intelligence_evening") }
}