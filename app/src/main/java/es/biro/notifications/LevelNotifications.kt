package es.biro.notifications

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.room.Room
import es.biro.MainActivity
import es.biro.R
import es.biro.core.*
import es.biro.data.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@android.annotation.SuppressLint("ApplySharedPref", "UseKtx")
class LevelNotifications(
    private val context: Context,
    private val clock: Clock = Clock.systemUTC(),
) {
    companion object {
        const val CHANNEL = "level_changes"
        private val mutex = Mutex()
        private val names = listOf("Verde", "Amarillo", "Naranja", "Rojo")
    }

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val checkpoint =
        context.getSharedPreferences("level_notification_checkpoint", Context.MODE_PRIVATE)

    private fun alarmIntent() =
        PendingIntent.getBroadcast(
            context,
            20,
            Intent(context, LevelAlarmReceiver::class.java).setAction("es.biro.CHECK_LEVEL"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun permitted(): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED) && manager.areNotificationsEnabled()

    fun exactPermitted(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    private fun channel() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Cambios de nivel", NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    description = "Avisos de subida a amarillo, naranja y rojo de la estimación"
                    enableVibration(true)
                }
        )
    }

    private fun post(id: Int, title: String, text: String, at: Long) {
        if (!permitted()) return
        channel()
        val open =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setWhen(at)
                .setShowWhen(true)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setCategory(Notification.CATEGORY_STATUS)
                .build()
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            /* Permission may be revoked between check and delivery. */
        }
    }

    fun test() {
        post(
            19,
            "Biro · aviso de prueba",
            "Notificaciones activas. Este aviso no representa un cambio real de nivel.",
            clock.millis(),
        )
    }

    /** Alarm and foreground updates share a persistent checkpoint, preventing duplicate alerts. */
    suspend fun refresh() =
        mutex.withLock {
            val settings = Preferences(context).settings.first()
            alarms.cancel(alarmIntent())
            if (
                !settings.notifications ||
                    !permitted() ||
                    manager.getNotificationChannel(CHANNEL)?.importance ==
                        NotificationManager.IMPORTANCE_NONE
            ) {
                checkpoint.edit().clear().commit()
                return@withLock
            }
            val db =
                Room.databaseBuilder(context, BiroDatabase::class.java, "biro.db")
                    .addMigrations(MIGRATION_1_2)
                    .build()
            try {
                val bundle =
                    db.dao().latest()
                        ?: run {
                            checkpoint.edit().clear().commit()
                            return@withLock
                        }
                val timeline = bundle.timeline()
                val model = AlcoholModel(clock)
                val now = clock.millis()
                val signature =
                    "${bundle.session.id}:${timeline.hashCode()}:${settings.thresholds.hashCode()}"
                val previous =
                    if (checkpoint.getString("signature", null) == signature)
                        checkpoint.getLong("evaluatedAt", now).coerceAtMost(now)
                    else now
                val crossed = model.upwardCrossings(timeline, settings.thresholds, previous, now)
                // Persist first; an already delivered crossing is not repeated after process death.
                checkpoint
                    .edit()
                    .putString("signature", signature)
                    .putLong("evaluatedAt", now)
                    .commit()
                crossed.forEach { crossing ->
                    val time =
                        DateTimeFormatter.ofPattern("HH:mm")
                            .withZone(ZoneId.systemDefault())
                            .format(Instant.ofEpochMilli(crossing.at))
                    val amount =
                        String.format(Locale.forLanguageTag("es-ES"), "%.2f", crossing.threshold)
                    val id = "${bundle.session.id}:${crossing.at}:${crossing.band}".hashCode()
                    post(
                        id,
                        "Estimación: nivel ${names[crossing.band]}",
                        "A las $time la estimación alcanzó $amount g/L. Orientativa; no determina si puedes conducir.",
                        crossing.at,
                    )
                }
                model.upwardCrossings(timeline, settings.thresholds, now).firstOrNull()?.let { next
                    ->
                    val at = maxOf(now + 1000, next.at)
                    // Exact alarms require explicit user access on Android 12+. Fall back without
                    // crashing.
                    try {
                        if (exactPermitted())
                            alarms.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                at,
                                alarmIntent(),
                            )
                        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
                    } catch (_: SecurityException) {
                        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
                    }
                }
            } finally {
                db.close()
            }
        }
}

class LevelAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action !in
                setOf(
                    "es.biro.CHECK_LEVEL",
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
                )
        )
            return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                LevelNotifications(context.applicationContext).refresh()
            } catch (error: Exception) {
                android.util.Log.e(
                    "BiroNotifications",
                    "No se pudieron actualizar los avisos",
                    error,
                )
            } finally {
                pending.finish()
            }
        }
    }
}
