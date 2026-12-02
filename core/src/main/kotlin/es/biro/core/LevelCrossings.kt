package es.biro.core

import kotlin.math.ceil

/** Upward crossings only; no downward notifications and no polling approximation. */
data class LevelCrossing(val at: Long, val band: Int, val threshold: Double)

fun AlcoholModel.upwardCrossings(
    timeline: Timeline,
    thresholds: Thresholds,
    after: Long,
    until: Long = Long.MAX_VALUE,
): List<LevelCrossing> {
    val edges =
        (listOf(timeline.start) + timeline.doses.flatMap { listOf(it.start, it.end) })
            .distinct()
            .sorted()
    val limits = listOf(thresholds.yellow, thresholds.orange, thresholds.red)
    return edges
        .zipWithNext()
        .flatMap { (a, b) ->
            val low = valueAt(timeline, a)
            val high = valueAt(timeline, b)
            if (high <= low) emptyList()
            else
                limits.mapIndexedNotNull { index, threshold ->
                    if (low < threshold && high >= threshold) {
                        // Ceil ensures the notification is never scheduled before the mathematical
                        // crossing.
                        val at = a + ceil((threshold - low) / (high - low) * (b - a)).toLong()
                        if (at > after && at <= until) LevelCrossing(at, index + 1, threshold)
                        else null
                    } else null
                }
        }
        .sortedBy { it.at }
}
