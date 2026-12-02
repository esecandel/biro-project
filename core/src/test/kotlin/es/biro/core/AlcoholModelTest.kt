package es.biro.core

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class AlcoholModelTest {
    private val start = 1_000_000L
    private val hour = HOUR_MS.toLong()
    private val model =
        AlcoholModel(Clock.fixed(Instant.ofEpochMilli(start + hour), ZoneOffset.UTC))
    private val profile = Profile(70.0, Physiology.MALE)
    private val beer = Beverage("Cerveza", 330.0, 5.0)

    private fun timeline(vararg doses: Dose) = Timeline(start, doses = doses.toList())

    @Test
    fun `grams and units match reproducible example`() {
        assertEquals(13.0185, beer.grams, 1e-8)
        assertEquals(0.2734978991596639, model.dose(beer, profile, start).potential, 1e-10)
    }

    @Test
    fun `empty and zero strength remain zero`() {
        assertEquals(0.0, model.current(timeline()), 0.0)
        assertEquals(
            0.0,
            model.current(timeline(model.dose(Beverage("Sin", 330.0, 0.0), profile, start))),
            0.0,
        )
    }

    @Test
    fun `gradual absorption rises then falls`() {
        val t = timeline(model.dose(beer, profile, start))
        assertEquals(0.0, model.valueAt(t, start), 0.0)
        assertEquals(0.06174894957983195, model.valueAt(t, start + hour / 2), 1e-10)
        assertEquals(0.1234978991596639, model.current(t), 1e-10)
        assertEquals(0.0484978991596639, model.valueAt(t, start + hour + hour / 2), 1e-10)
        assertEquals(0.0, model.valueAt(t, start + hour * 2), 0.0)
    }

    @Test
    fun `elimination applied once to pooled drinks`() {
        val d = model.dose(beer, profile, start)
        assertEquals(d.potential * 2 - ELIMINATION, model.current(timeline(d, d)), 1e-10)
    }

    @Test
    fun `out of order and corrected drinks recompute deterministically`() {
        val a = model.dose(beer, profile, start)
        val b = model.dose(beer, profile, start + hour / 2)
        assertEquals(model.current(timeline(a, b)), model.current(timeline(b, a)), 0.0)
        assertTrue(model.current(timeline(a, b)) > model.current(timeline(a)))
    }

    @Test
    fun `long gaps do not pre eliminate a later beverage`() {
        val a = model.dose(beer, profile, start)
        val b = model.dose(beer, profile, start + 10 * hour)
        assertEquals(
            a.potential - ELIMINATION,
            model.valueAt(timeline(a, b), start + 11 * hour),
            1e-10,
        )
    }

    @Test
    fun `low input cannot produce negative values`() {
        val tiny = model.dose(Beverage("Pequeña", 1.0, 1.0), profile, start)
        assertEquals(0.0, model.current(timeline(tiny)), 0.0)
        assertEquals(0.0, model.valueAt(timeline(tiny), start + 100 * hour), 0.0)
    }

    @Test
    fun `carry forward during absorption equals original at future times`() {
        val original = timeline(model.dose(beer, profile, start))
        val carry = model.carryForward(original, start + hour / 3)
        for (minutes in listOf(20L, 30L, 60L, 90L, 120L)) {
            val at = start + minutes * 60_000
            assertEquals(model.valueAt(original, at), model.valueAt(carry, at), 1e-10)
        }
        assertEquals(1, carry.doses.size)
        assertTrue(carry.doses.single().potential < original.doses.single().potential)
    }

    @Test
    fun `carry after absorption stores only residual concentration`() {
        val original = timeline(model.dose(beer, profile, start))
        val carry = model.carryForward(original, start + hour)
        assertTrue(carry.doses.isEmpty())
        assertEquals(model.current(original), carry.initial, 1e-10)
        assertEquals(
            model.valueAt(original, start + hour * 2),
            model.valueAt(carry, start + hour * 2),
            1e-10,
        )
    }

    @Test
    fun `new session with drink preserves residual without duplicating inputs`() {
        val original = timeline(model.dose(beer, profile, start))
        val at = start + hour / 2
        val added = model.dose(beer, profile, at)
        val carry = model.carryForward(original, at)
        val next = carry.copy(doses = carry.doses + added)
        val combined = original.copy(doses = original.doses + added)
        assertEquals(
            model.valueAt(combined, start + hour),
            model.valueAt(next, start + hour),
            1e-10,
        )
    }

    @Test
    fun `projection includes zero tail`() {
        val t = timeline(model.dose(beer, profile, start))
        assertEquals(0.0, model.valueAt(t, model.projectionEnd(t, start + hour / 2)), 1e-10)
    }

    @Test
    fun `threshold boundaries belong to upper interval`() {
        val thresholds = Thresholds()
        assertEquals(0, thresholds.band(0.19999))
        assertEquals(1, thresholds.band(0.2))
        assertEquals(2, thresholds.band(0.5))
        assertEquals(3, thresholds.band(0.8))
    }

    @Test
    fun `reject invalid inputs including nonfinite values`() {
        listOf(-1.0, 0.0, 351.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { value ->
            invalid { Profile(value, Physiology.MALE) }
        }
        invalid { Beverage(" ", 330.0, 5.0) }
        invalid { Beverage("X", 0.0, 5.0) }
        invalid { Beverage("X", 330.0, -1.0) }
        invalid { Beverage("X", 330.0, 101.0) }
        invalid { Beverage("X", Double.NaN, 5.0) }
        invalid { Thresholds(0.5, 0.2, 0.8) }
        invalid { Thresholds(0.2, 0.2, 0.8) }
        invalid { Thresholds(0.2, 0.5, Double.NaN) }
    }

    @Test
    fun `validate times against session and current clock`() {
        ConsumptionRules.validateTime(start, start, null, start + hour)
        ConsumptionRules.validateTime(start + hour, start, start + hour, start + 2 * hour)
        invalid { ConsumptionRules.validateTime(start - 1, start, null, start + hour) }
        invalid { ConsumptionRules.validateTime(start + hour + 1, start, null, start + hour) }
        invalid {
            ConsumptionRules.validateTime(start + hour, start, start + hour / 2, start + 2 * hour)
        }
    }

    private fun invalid(block: () -> Unit) {
        try {
            block()
            fail("Expected invalid input")
        } catch (_: IllegalArgumentException) {}
    }
}
