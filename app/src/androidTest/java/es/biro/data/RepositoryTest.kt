package es.biro.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.biro.core.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: BiroDatabase
    private lateinit var repo: Repository
    private val clock = MutableClock(1_800_000_000_000)
    private val beer = Beverage("Cerveza", 330.0, 5.0)

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BiroDatabase::class.java).build()
        repo = Repository(db, clock)
    }

    @After
    fun close() {
        db.close()
    }

    private suspend fun prepare(): Long {
        repo.seed()
        repo.saveProfile(Profile(70.0, Physiology.MALE))
        return repo.start()
    }

    @Test
    fun copiedValuesAndRecovery() = runTest {
        val id = prepare()
        val favorite = repo.dao.observeFavorites().first().first()
        repo.saveDrink(0, id, favorite.beverage(), clock.millis())
        repo.saveFavorite(favorite.id, Beverage("Editada", 100.0, 1.0))
        repo.saveProfile(Profile(90.0, Physiology.FEMALE))
        val recoveredRepository = Repository(db, clock)
        val saved = recoveredRepository.dao.latest()!!
        assertEquals(70.0, saved.session.weightKg, 0.0)
        assertEquals("MALE", saved.session.physiology)
        assertEquals(favorite.name, saved.drinks.single().name)
        assertEquals(favorite.volumeMl, saved.drinks.single().volumeMl, 0.0)
        assertEquals(id, saved.session.id)
    }

    @Test
    fun onlyOneActiveSession() = runTest {
        prepare()
        try {
            repo.start()
            fail()
        } catch (_: IllegalArgumentException) {}
        assertEquals(1, repo.dao.observeSessions().first().size)
    }

    @Test
    fun residualAcrossSessionsMatchesContinuousSimulation() = runTest {
        val firstId = prepare()
        repo.saveDrink(0, firstId, beer, clock.millis())
        clock.time += 20 * 60_000
        repo.finish(firstId)
        val original = repo.dao.latest()!!.timeline()
        clock.time += 10 * 60_000
        val secondId = repo.start()
        val second = repo.dao.session(secondId)!!.timeline()
        val model = AlcoholModel(clock)
        assertEquals(
            model.valueAt(original, clock.time + 30 * 60_000),
            model.valueAt(second, clock.time + 30 * 60_000),
            1e-10,
        )
        assertEquals(0, repo.dao.session(secondId)!!.drinks.size)
        assertEquals(1, second.doses.size)
    }

    @Test
    fun editAndRemoveDrinkThenCascadeDeleteSession() = runTest {
        val id = prepare()
        repo.saveDrink(0, id, beer, clock.millis())
        clock.time += 1000
        val drink = repo.dao.latest()!!.drinks.single()
        repo.saveDrink(drink.id, id, Beverage("Vino", 150.0, 13.0), clock.millis())
        assertEquals("Vino", repo.dao.latest()!!.drinks.single().name)
        repo.deleteDrink(repo.dao.latest()!!.drinks.single())
        assertTrue(repo.dao.latest()!!.drinks.isEmpty())
        repo.finish(id)
        repo.deleteSession(id)
        assertNull(repo.dao.latest())
    }

    @Test
    fun invalidTimeDoesNotWrite() = runTest {
        val id = prepare()
        try {
            repo.saveDrink(0, id, beer, clock.millis() + 1)
            fail()
        } catch (_: IllegalArgumentException) {}
        assertTrue(repo.dao.latest()!!.drinks.isEmpty())
    }

    @Test
    fun favoritesSeedOnlyOnce() = runTest {
        repo.seed()
        repo.dao.observeFavorites().first().forEach { repo.dao.deleteFavorite(it) }
        repo.seed()
        assertTrue(repo.dao.observeFavorites().first().isEmpty())
    }

    @Test
    fun olderSessionRemainsImmutableAfterStartingNext() = runTest {
        val first = prepare()
        repo.finish(first)
        clock.time += 60_000
        repo.start()
        try {
            repo.saveDrink(0, first, beer, clock.time - 60_000)
            fail()
        } catch (_: IllegalArgumentException) {}
    }

    @Test
    fun survivesDatabaseReopen() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "biro-test-${System.nanoTime()}.db"
        fun open() = Room.databaseBuilder(context, BiroDatabase::class.java, name).build()
        var disk = open()
        try {
            val first = Repository(disk, clock)
            first.saveProfile(Profile(70.0, Physiology.MALE))
            val id = first.start()
            first.saveDrink(0, id, beer, clock.millis())
            disk.close()
            disk = open()
            val restored = Repository(disk, clock).dao.latest()!!
            assertEquals(id, restored.session.id)
            assertEquals(1, restored.session.active)
            assertEquals(beer.grams, restored.drinks.single().beverage().grams, 0.0)
        } finally {
            disk.close()
            context.deleteDatabase(name)
        }
    }

    private class MutableClock(var time: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(time)
    }
}
