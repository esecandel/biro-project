package es.biro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.biro.core.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.max

@Composable
internal fun AlcoholChart(
    timeline: Timeline,
    markers: List<Long>,
    reference: Long,
    model: AlcoholModel,
) {
    val end =
        remember(timeline, reference) {
            timeline.start +
                (ceil(
                        max(
                            6 * HOUR_MS,
                            (model.projectionEnd(timeline, reference) - timeline.start).toDouble(),
                        ) / HOUR_MS
                    ) * HOUR_MS)
                    .toLong()
        }
    val points =
        remember(timeline, end, reference) {
            ((0..180).map { timeline.start + ((end - timeline.start) * it / 180) } +
                    markers +
                    reference +
                    timeline.doses.flatMap { listOf(it.start, it.end) })
                .filter { it in timeline.start..end }
                .distinct()
                .sorted()
                .map { it to model.valueAt(timeline, it) }
        }
    val maxY = max(0.2, (points.maxOfOrNull { it.second } ?: 0.0) * 1.15)
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val projection = MaterialTheme.colorScheme.tertiary
    val format = remember {
        DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())
    }
    val hours = (end - timeline.start) / HOUR_MS
    val step = max(1, ceil(hours / 24).toInt())
    val ticks =
        remember(timeline.start, end) {
            (0..hours.toInt() step step)
                .map { timeline.start + it * HOUR_MS.toLong() }
                .let { if (it.last() == end) it else it + end }
        }
    val timeFormat = remember {
        DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
    }
    Text(
        "Mínimo 6 horas · Desliza la gráfica para ver todas las horas",
        style = MaterialTheme.typography.bodySmall,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.height(220.dp).widthIn(min = 46.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("${number(maxY)}\ng/L", style = MaterialTheme.typography.labelSmall)
            Text(number(maxY / 2), style = MaterialTheme.typography.labelSmall)
            Text("0", style = MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            val chartWidth = max(6.0, hours.coerceAtMost(240.0)) * 96
            Canvas(
                Modifier.width(chartWidth.dp).height(220.dp).semantics {
                    contentDescription =
                        "Curva estimada. Máximo representado ${number(points.maxOfOrNull { it.second } ?: 0.0)} g/L. ${markers.size} consumos. Incluye proyección sin nuevas bebidas."
                }
            ) {
                val inset = 6.dp.toPx()
                fun x(at: Long) =
                    inset +
                        ((at - timeline.start).toDouble() / (end - timeline.start) *
                                (size.width - 2 * inset))
                            .toFloat()
                fun y(value: Double) =
                    size.height - inset - (value / maxY * (size.height - 2 * inset)).toFloat()
                listOf(0.0, maxY / 2, maxY).forEach {
                    drawLine(
                        grid,
                        Offset(inset, y(it)),
                        Offset(size.width - inset, y(it)),
                        1.dp.toPx(),
                    )
                }
                fun path(subset: List<Pair<Long, Double>>): Path =
                    Path().apply {
                        subset.forEachIndexed { i, (at, value) ->
                            if (i == 0) moveTo(x(at), y(value)) else lineTo(x(at), y(value))
                        }
                    }
                drawPath(
                    path(points.filter { it.first <= reference }),
                    line,
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawPath(
                    path(points.filter { it.first >= reference }),
                    projection,
                    style =
                        Stroke(
                            width = 3.dp.toPx(),
                            pathEffect =
                                PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx())),
                        ),
                )
                if (reference in timeline.start..end)
                    drawLine(
                        grid,
                        Offset(x(reference), inset),
                        Offset(x(reference), size.height - inset),
                        1.dp.toPx(),
                        pathEffect =
                            PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                    )
                ticks.forEach { at ->
                    drawLine(
                        grid,
                        Offset(x(at), inset),
                        Offset(x(at), size.height - inset),
                        1.dp.toPx(),
                    )
                }
                markers.forEach {
                    drawCircle(line, 4.dp.toPx(), Offset(x(it), y(model.valueAt(timeline, it))))
                }
            }
            Box(Modifier.width(chartWidth.dp).height(32.dp)) {
                ticks.forEach { at ->
                    val fraction = (at - timeline.start).toDouble() / (end - timeline.start)
                    Text(
                        timeFormat.format(Instant.ofEpochMilli(at)),
                        Modifier.offset(x = ((chartWidth - 48) * fraction).dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            format.format(Instant.ofEpochMilli(timeline.start)),
            style = MaterialTheme.typography.labelSmall,
        )
        Text(format.format(Instant.ofEpochMilli(end)), style = MaterialTheme.typography.labelSmall)
    }
    Text(
        "Fin del periodo registrado: ${date(reference)}",
        style = MaterialTheme.typography.bodySmall,
    )
}
