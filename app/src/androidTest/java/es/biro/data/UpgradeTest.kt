package es.biro.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import es.biro.core.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*

class UpgradeTest {
    @get:Rule
    val migration =
        MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), BiroDatabase::class.java)

    @Test
    fun migrationPreservesExistingProfileFavoritesAndSessions() {
        migration.createDatabase("migration-entries", 1).apply {
            execSQL("INSERT INTO profile VALUES (1, 80.0, 'MALE')")
            execSQL("INSERT INTO favorites VALUES (1, 'Mi favorito', 330.0, 5.0)")
            execSQL(
                "INSERT INTO sessions VALUES (1, 1000, NULL, 1, 80.0, 'MALE', 0.0, 0.68, 0.15, 3600000, 'widmark-linear-1')"
            )
            execSQL("INSERT INTO consumptions VALUES (1, 1, 'Mi bebida', 330.0, 5.0, 1000)")
            close()
        }
        migration.runMigrationsAndValidate("migration-entries", 2, true, MIGRATION_1_2).apply {
            query("SELECT weightKg FROM profile").use {
                assertTrue(it.moveToFirst())
                assertEquals(80.0, it.getDouble(0), 0.0)
            }
            query("SELECT name FROM consumptions").use {
                assertTrue(it.moveToFirst())
                assertEquals("Mi bebida", it.getString(0))
            }
            query("SELECT name FROM favorites").use {
                assertTrue(it.moveToFirst())
                assertEquals("Mi favorito", it.getString(0))
            }
            query("SELECT COUNT(*) FROM session_entries").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            close()
        }
    }

    @Test
    fun waterAndFoodPersistWithoutChangingAlcoholCurve() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BiroDatabase::class.java).build()
        try {
            val now = 1_800_000_000_000L
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            repo.saveProfile(Profile(70.0, Physiology.MALE))
            val id = repo.start()
            repo.saveDrink(0, id, Beverage("Cerveza", 330.0, 5.0), now)
            val before = db.dao().latest()!!.timeline()
            repo.saveEntry(0, id, SessionEntry(EntryKind.WATER, "Vaso", 250.0), now)
            repo.saveEntry(0, id, SessionEntry(EntryKind.FOOD, "Cena", null), now)
            val after = db.dao().latest()!!
            assertEquals(2, after.entries.size)
            assertEquals(before, after.timeline())
            repo.finish(id)
            val water = after.entries.first { it.kind == "WATER" }
            repo.saveEntry(water.id, id, SessionEntry(EntryKind.WATER, "Vaso grande", 400.0), now)
            assertEquals(
                400.0,
                db.dao().latest()!!.entries.first { it.kind == "WATER" }.volumeMl!!,
                0.0,
            )
            repo.deleteEntry(db.dao().latest()!!.entries.first { it.kind == "FOOD" })
            assertEquals(1, db.dao().latest()!!.entries.size)
            repo.deleteSession(id)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM session_entries").use {
                it.moveToFirst()
                assertEquals(0, it.getInt(0))
            }
        } finally {
            db.close()
        }
    }
}
