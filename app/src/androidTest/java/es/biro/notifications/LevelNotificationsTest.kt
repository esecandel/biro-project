package es.biro.notifications

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import es.biro.core.*
import es.biro.data.*
import java.time.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LevelNotificationsTest {
    @Test
    fun crossingNotificationsSurviveCoordinatorRecreationAndDoNotRepeat() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation()
                .uiAutomation
                .grantRuntimePermission(
                    context.packageName,
                    "android.permission.POST_NOTIFICATIONS",
                )
        }
        context.deleteDatabase("biro.db")
        context
            .getSharedPreferences("level_notification_checkpoint", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancelAll()
        val db =
            Room.databaseBuilder(context, BiroDatabase::class.java, "biro.db")
                .addMigrations(MIGRATION_1_2)
                .build()
        val preferences = Preferences(context)
        try {
            preferences.save(Settings(notifications = true))
            val clock = MutableClock(System.currentTimeMillis())
            val repo = Repository(db, clock)
            repo.saveProfile(Profile(70.0, Physiology.MALE))
            val id = repo.start()
            repo.saveDrink(0, id, Beverage("Prueba sintética", 200.0, 40.0), clock.millis())
            LevelNotifications(context, clock).refresh()
            assertTrue(manager.activeNotifications.isEmpty())
            clock.time += HOUR_MS.toLong()
            LevelNotifications(context, clock).refresh()
            assertEquals(3, manager.activeNotifications.size)
            assertEquals(
                setOf(
                    "Estimación: nivel Amarillo",
                    "Estimación: nivel Naranja",
                    "Estimación: nivel Rojo",
                ),
                manager.activeNotifications
                    .map { it.notification.extras.getString("android.title") }
                    .toSet(),
            )
            LevelNotifications(context, clock).refresh()
            assertEquals(3, manager.activeNotifications.size)
            preferences.save(Settings(notifications = false))
            LevelNotifications(context, clock).refresh()
            assertFalse(
                context
                    .getSharedPreferences("level_notification_checkpoint", Context.MODE_PRIVATE)
                    .contains("signature")
            )
        } finally {
            preferences.save(Settings())
            LevelNotifications(context).refresh()
            manager.cancelAll()
            db.close()
        }
    }

    @Test
    fun scheduledAlarmPostsWithoutAnActivity() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= 33)
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                "android.permission.POST_NOTIFICATIONS",
            )
        if (Build.VERSION.SDK_INT >= 31) {
            instrumentation.uiAutomation
                .executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow")
                .use { descriptor ->
                    java.io.FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
                }
        }
        val coordinator = LevelNotifications(context)
        assertTrue(
            "El emulador de pruebas debe permitir alarmas precisas",
            coordinator.exactPermitted(),
        )
        context.deleteDatabase("biro.db")
        context
            .getSharedPreferences("level_notification_checkpoint", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancelAll()
        val db =
            Room.databaseBuilder(context, BiroDatabase::class.java, "biro.db")
                .addMigrations(MIGRATION_1_2)
                .build()
        val preferences = Preferences(context)
        try {
            preferences.save(
                Settings(thresholds = Thresholds(0.002, 0.004, 0.006), notifications = true)
            )
            val repo = Repository(db)
            repo.saveProfile(Profile(70.0, Physiology.MALE))
            val id = repo.start()
            repo.saveDrink(
                0,
                id,
                Beverage("Prueba sintética", 200.0, 40.0),
                System.currentTimeMillis(),
            )
            coordinator.refresh()
            val deadline = android.os.SystemClock.elapsedRealtime() + 20_000
            while (
                manager.activeNotifications.isEmpty() &&
                    android.os.SystemClock.elapsedRealtime() < deadline
            ) Thread.sleep(200)
            assertTrue(
                "El receptor debe publicar el aviso sin actividad abierta",
                manager.activeNotifications.any {
                    it.notification.extras.getString("android.title") ==
                        "Estimación: nivel Amarillo"
                },
            )
        } finally {
            preferences.save(Settings())
            coordinator.refresh()
            manager.cancelAll()
            db.close()
        }
    }

    private class MutableClock(var time: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(time)
    }
}
