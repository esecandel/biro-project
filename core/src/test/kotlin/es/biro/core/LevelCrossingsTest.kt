package es.biro.core

import org.junit.Assert.*
import org.junit.Test

class LevelCrossingsTest {
    private val model = AlcoholModel()
    private val hour = HOUR_MS.toLong()

    @Test
    fun `finds all three upward crossings exactly once`() {
        val t = Timeline(0, doses = listOf(Dose(0, hour, 1.15)))
        val events = model.upwardCrossings(t, Thresholds(), 0)
        assertEquals(listOf(1, 2, 3), events.map { it.band })
        listOf(720_000L, 1_800_000L, 2_880_000L).zip(events).forEach { (expected, actual) ->
            assertTrue(actual.at in expected..expected + 1)
        }
        assertTrue(model.upwardCrossings(t, Thresholds(), events.last().at).isEmpty())
    }

    @Test
    fun `delayed evaluation keeps crossings even if value fell afterwards`() {
        val t = Timeline(0, doses = listOf(Dose(0, hour, 1.15)))
        assertEquals(0.0, model.valueAt(t, 10 * hour), 0.0)
        assertEquals(3, model.upwardCrossings(t, Thresholds(), 0, 10 * hour).size)
    }

    @Test
    fun `notifies again on a new rise after falling below threshold`() {
        val t = Timeline(0, doses = listOf(Dose(0, hour, 0.45), Dose(4 * hour, 5 * hour, 0.45)))
        assertEquals(listOf(1, 1), model.upwardCrossings(t, Thresholds(), 0).map { it.band })
    }

    @Test
    fun `does not notify residual level or falling transitions`() {
        assertTrue(model.upwardCrossings(Timeline(0, initial = 1.2), Thresholds(), 0).isEmpty())
    }

    @Test
    fun `crossing on absorption boundary is not duplicated`() {
        val t = Timeline(0, doses = listOf(Dose(0, hour, 0.65), Dose(hour, 2 * hour, 0.65)))
        val events = model.upwardCrossings(t, Thresholds(), 0)
        assertEquals(1, events.count { it.band == 2 })
        assertEquals(hour, events.first { it.band == 2 }.at)
    }

    @Test
    fun `entries validate water volume and food description`() {
        SessionEntry(EntryKind.WATER, "Vaso", 250.0)
        SessionEntry(EntryKind.FOOD, "Cena", null)
        invalid { SessionEntry(EntryKind.WATER, "Agua", 0.0) }
        invalid { SessionEntry(EntryKind.WATER, "Agua", Double.NaN) }
        invalid { SessionEntry(EntryKind.FOOD, "", null) }
        invalid { SessionEntry(EntryKind.FOOD, "Cena", 250.0) }
    }

    private fun invalid(block: () -> Unit) {
        try {
            block()
            fail()
        } catch (_: IllegalArgumentException) {}
    }
}
