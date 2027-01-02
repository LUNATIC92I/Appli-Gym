package com.banaye.gym.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.banaye.domain.fr
import com.patrykandpatrick.vico.compose.cartesian.*
import com.patrykandpatrick.vico.compose.cartesian.axis.*
import com.patrykandpatrick.vico.compose.cartesian.layer.*
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.common.*
import com.patrykandpatrick.vico.compose.common.component.*
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.core.cartesian.*
import com.patrykandpatrick.vico.core.cartesian.axis.*
import com.patrykandpatrick.vico.core.cartesian.data.*
import com.patrykandpatrick.vico.core.cartesian.layer.*
import com.patrykandpatrick.vico.core.cartesian.marker.*
import com.patrykandpatrick.vico.core.common.*
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import java.time.LocalDate

@Composable private fun grow(key: Any?, ms: Int = 900): Float { val motion = LocalMotion.current; val a = remember(key) { Animatable(if (motion) 0f else 1f) }; LaunchedEffect(key) { a.animateTo(1f, tween(ms, easing = FastOutSlowInEasing)) }; return a.value }

/** Anneau de progression animé. */
@Composable fun Ring(fraction: Float, modifier: Modifier = Modifier, width: Dp = 10.dp, color: Color = C.orange, track: Color = C.line, content: @Composable BoxScope.() -> Unit = {}) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), if (LocalMotion.current) tween(900, easing = FastOutSlowInEasing) else snap(), label = "anneau"); var shown by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { shown = true }
    val g by animateFloatAsState(if (shown) 1f else 0f, if (LocalMotion.current) tween(900) else snap(), label = "entree")
    Box(modifier, Alignment.Center) { Canvas(Modifier.matchParentSize()) { val w = width.toPx(); val s = Size(size.minDimension - w, size.minDimension - w); val o = Offset((size.width - s.width) / 2, (size.height - s.height) / 2); drawArc(track, 0f, 360f, false, o, s, style = Stroke(w)); if (f > 0) drawArc(color, -90f, 360f * f * g, false, o, s, style = Stroke(w, cap = StrokeCap.Round)) }; content() }
}
@Composable fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = C.orange, height: Dp = 8.dp) { val f = fraction.coerceIn(0f, 1f) * grow("b"); Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(C.line)) { Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(color)) } }

/** Barres de la semaine : valeur par jour, jour courant mis en avant. */
@Composable fun WeekBars(values: List<Double>, today: Int?, modifier: Modifier = Modifier, planned: Set<Int> = emptySet(), describe: String) {
    val g = grow(values); val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    Row(modifier.fillMaxWidth().semantics(true) { contentDescription = describe }, Arrangement.spacedBy(8.dp), Alignment.Bottom) { values.forEachIndexed { i, v -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(84.dp), Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(if (i + 1 in planned) Color(0xFF2E2E2E) else C.deep)); if (v > 0) Box(Modifier.fillMaxWidth().fillMaxHeight(((v / max).toFloat() * .9f + .1f) * g).clip(RoundedCornerShape(6.dp)).background(C.orange)) }
        Spacer(Modifier.height(6.dp)); Text(dayLetters[i], style = T.label, color = if (i + 1 == today) C.orange else C.grey)
    } } }
}
data class Slice(val label: String, val value: Double, val color: Color)
@Composable fun Donut(slices: List<Slice>, modifier: Modifier = Modifier, width: Dp = 16.dp, content: @Composable BoxScope.() -> Unit) { val g = grow("d"); val t = slices.sumOf { it.value }.takeIf { it > 0 } ?: 1.0
    Box(modifier, Alignment.Center) { Canvas(Modifier.matchParentSize()) { val w = width.toPx(); val s = Size(size.minDimension - w, size.minDimension - w); val o = Offset((size.width - s.width) / 2, (size.height - s.height) / 2); var a = -90f; slices.forEach { val d = (it.value / t * 360).toFloat() * g; drawArc(it.color, a + 1.5f, (d - 3f).coerceAtLeast(.5f), false, o, s, style = Stroke(w)); a += d } }; content() } }

/** Courbe interactive (Vico) : toucher pour lire une valeur, glisser pour parcourir, pincer pour agrandir. */
@Composable fun TimeChart(points: List<Pair<LocalDate, Double>>, unit: String, describe: String, modifier: Modifier = Modifier, target: Double? = null, digits: Int = 1) {
    val producer = remember { CartesianChartModelProducer() }; val motion = LocalMotion.current
    val x = points.map { it.first.toEpochDay() }; val y = points.map { it.second }
    LaunchedEffect(points) { if (points.isNotEmpty()) producer.runTransaction { lineSeries { series(x, y) } } }
    val lo = minOf(y.min(), target ?: y.min()); val hi = maxOf(y.max(), target ?: y.max()); val ticks = remember(lo, hi) { com.banaye.domain.Stats.ticks(lo - (hi - lo) * .05, hi + (hi - lo) * .05 + if (hi == lo) 1.0 else 0.0) }
    val label = rememberTextComponent(color = C.grey, padding = insets(4.dp, 2.dp)); val grid = rememberAxisGuidelineComponent(fill(C.line), shape = com.patrykandpatrick.vico.core.common.shape.Shape.Rectangle)
    val line = LineCartesianLayer.rememberLine(LineCartesianLayer.LineFill.single(fill(C.orange)), LineCartesianLayer.LineStroke.continuous(2.5.dp, StrokeCap.Round), LineCartesianLayer.AreaFill.single(fill(ShaderProvider.verticalGradient(arrayOf(C.orange.copy(alpha = .35f), Color.Transparent)))), if (points.size <= 40) LineCartesianLayer.PointProvider.single(LineCartesianLayer.point(rememberShapeComponent(fill(C.orange), CorneredShape.Pill, strokeFill = fill(C.card), strokeThickness = 2.dp), 9.dp)) else null)
    val marker = rememberDefaultCartesianMarker(rememberTextComponent(color = C.black, padding = insets(8.dp, 4.dp), background = rememberShapeComponent(fill(C.orange), CorneredShape.rounded(8f))), valueFormatter = remember(unit) { DefaultCartesianMarker.ValueFormatter { _, t -> val p = (t.first() as LineCartesianLayerMarkerTarget).points.first().entry; "${LocalDate.ofEpochDay(p.x.toLong()).short()}  ${fr(p.y, digits)} $unit" } }, guideline = grid)
    CartesianChartHost(
        rememberCartesianChart(
            rememberLineCartesianLayer(LineCartesianLayer.LineProvider.series(line), rangeProvider = remember(ticks) { CartesianLayerRangeProvider.fixed(minY = ticks.first(), maxY = ticks.last()) }),
            startAxis = VerticalAxis.rememberStart(line = null, label = label, tick = null, guideline = grid, valueFormatter = remember { CartesianValueFormatter { _, v, _ -> fr(v, digits) } }, itemPlacer = remember(ticks) { VerticalAxis.ItemPlacer.step({ ticks[1] - ticks[0] }) }),
            bottomAxis = HorizontalAxis.rememberBottom(line = rememberAxisLineComponent(fill(C.line)), label = label, tick = null, guideline = null, valueFormatter = remember { CartesianValueFormatter { _, v, _ -> LocalDate.ofEpochDay(v.toLong()).short() } }, itemPlacer = remember { HorizontalAxis.ItemPlacer.aligned() }),
            decorations = if (target != null) listOf(com.patrykandpatrick.vico.core.cartesian.decoration.HorizontalLine({ target }, rememberLineComponent(fill(C.white), 1.dp), rememberTextComponent(color = C.white, padding = insets(4.dp, 2.dp)), { "Objectif ${fr(target, 1)} $unit" })) else emptyList(),
            marker = marker
        ), producer, modifier.fillMaxWidth().height(220.dp).semantics { contentDescription = describe }, rememberVicoScrollState(initialScroll = Scroll.Absolute.End), rememberVicoZoomState(initialZoom = Zoom.Content), animationSpec = if (motion) tween(700) else null, animateIn = motion
    )
}
