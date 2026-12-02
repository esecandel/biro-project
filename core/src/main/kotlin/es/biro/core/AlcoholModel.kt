package es.biro.core

import java.time.Clock
import kotlin.math.max

const val MODEL_VERSION = "widmark-linear-1"
const val HOUR_MS = 3_600_000.0
const val ABSORPTION_MS = 3_600_000L
const val ELIMINATION = 0.15
const val NOTICE =
    "Estimación orientativa. No mide tu alcoholemia ni permite determinar si puedes conducir"

enum class Physiology(val distribution: Double, val label: String) {
    FEMALE(0.55, "Femenino"),
    MALE(0.68, "Masculino"),
}

data class Profile(val weightKg: Double, val physiology: Physiology) {
    init {
        require(weightKg.isFinite() && weightKg in 25.0..350.0) {
            "El peso debe estar entre 25 y 350 kg"
        }
    }
}

data class Beverage(val name: String, val volumeMl: Double, val abv: Double) {
    init {
        require(name.isNotBlank() && name.length <= 80) {
            "Introduce un nombre de hasta 80 caracteres"
        }
        require(volumeMl.isFinite() && volumeMl > 0 && volumeMl <= 5000) {
            "El volumen debe ser mayor que 0 y hasta 5000 ml"
        }
        require(abv.isFinite() && abv in 0.0..100.0) { "La graduación debe estar entre 0 y 100 %" }
    }

    val grams: Double
        get() = volumeMl * abv / 100.0 * 0.789
}

/**
 * Constant input in g/L over [start, end). This is a modelling assumption, not measured absorption.
 */
data class Dose(val start: Long, val end: Long, val potential: Double) {
    init {
        require(end > start && potential.isFinite() && potential >= 0)
    }

    val ratePerMs: Double
        get() = potential / (end - start)
}

data class Timeline(
    val start: Long,
    val initial: Double = 0.0,
    val doses: List<Dose> = emptyList(),
    val beta: Double = ELIMINATION,
) {
    init {
        require(initial.isFinite() && initial >= 0 && beta.isFinite() && beta > 0)
        require(doses.all { it.start >= start })
    }
}

data class Thresholds(val yellow: Double = 0.2, val orange: Double = 0.5, val red: Double = 0.8) {
    init {
        require(
            listOf(yellow, orange, red).all { it.isFinite() } &&
                yellow > 0 &&
                yellow < orange &&
                orange < red
        ) {
            "Los umbrales deben cumplir 0 < amarillo < naranja < rojo"
        }
    }

    fun band(value: Double): Int =
        when {
            value < yellow -> 0
            value < orange -> 1
            value < red -> 2
            else -> 3
        }
}

object ConsumptionRules {
    fun validateTime(at: Long, sessionStart: Long, sessionEnd: Long?, now: Long) {
        require(at >= sessionStart && at <= (sessionEnd ?: now) && at <= now) {
            "La fecha debe estar dentro de la sesión y no ser futura"
        }
    }
}

class AlcoholModel(private val clock: Clock = Clock.systemUTC()) {
    fun dose(beverage: Beverage, profile: Profile, at: Long): Dose =
        Dose(
            at,
            Math.addExact(at, ABSORPTION_MS),
            beverage.grams / (profile.weightKg * profile.physiology.distribution),
        )

    fun current(timeline: Timeline): Double = valueAt(timeline, clock.millis())

    /** Exact piecewise-linear integration. Elimination is applied once to the combined pool. */
    fun valueAt(timeline: Timeline, at: Long): Double {
        if (at < timeline.start) return 0.0
        val boundaries =
            (listOf(timeline.start, at) + timeline.doses.flatMap { listOf(it.start, it.end) })
                .filter { it in timeline.start..at }
                .distinct()
                .sorted()
        var value = timeline.initial
        boundaries.zipWithNext().forEach { (a, b) ->
            val input = timeline.doses.filter { it.start <= a && it.end > a }.sumOf { it.ratePerMs }
            value = max(0.0, value + (input - timeline.beta / HOUR_MS) * (b - a))
        }
        return value
    }

    /** Freezes only numerical residual state, without copying names or raw historical drinks. */
    fun carryForward(timeline: Timeline, at: Long): Timeline {
        require(at >= timeline.start)
        val remaining =
            timeline.doses
                .filter { it.end > at }
                .map {
                    val from = max(at, it.start)
                    Dose(from, it.end, it.ratePerMs * (it.end - from))
                }
        return Timeline(at, valueAt(timeline, at), remaining, timeline.beta)
    }

    fun projectionEnd(timeline: Timeline, reference: Long): Long {
        val absorptionEnd = max(reference, timeline.doses.maxOfOrNull { it.end } ?: timeline.start)
        return absorptionEnd +
            (valueAt(timeline, absorptionEnd) / timeline.beta * HOUR_MS).toLong() +
            60_000L
    }
}
