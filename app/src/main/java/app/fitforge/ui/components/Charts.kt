package app.fitforge.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import androidx.compose.foundation.shape.CircleShape
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme

@Composable
private fun EmptyChart(modifier: Modifier, message: String) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun labelFormatter(labels: List<String>) = CartesianValueFormatter { _, x, _ ->
    labels.getOrNull(x.toInt()) ?: " "
}

private val yFormatter = CartesianValueFormatter { _, y, _ ->
    if (y % 1.0 == 0.0) y.toInt().toString()
    else String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", y)
}

private fun niceStep(raw: Double): Double {
    if (raw <= 0) return 1.0
    val mag = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(raw)))
    val n = raw / mag
    val nice = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 2.5 -> 2.5
        n <= 5 -> 5.0
        else -> 10.0
    }
    return nice * mag
}

private fun labelSpacing(n: Int) = when {
    n <= 6 -> 1
    n <= 12 -> 2
    else -> (n + 5) / 6
}

@Composable
fun ColumnChart(
    values: List<Double>,
    labels: List<String>,
    color: Color,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Sem dados ainda",
    integerSteps: Boolean = false,
) {
    if (values.isEmpty() || values.all { it == 0.0 }) return EmptyChart(modifier, emptyMessage)
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(values) { producer.runTransaction { columnSeries { series(values) } } }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    ColumnCartesianLayer.ColumnProvider.series(
                        rememberLineComponent(fill = Fill(color), thickness = 14.dp, shape = RoundedCornerShape(50)),
                    ),
                ),
                startAxis = VerticalAxis.rememberStart(
                    valueFormatter = yFormatter,
                    itemPlacer = if (integerSteps) VerticalAxis.ItemPlacer.step({ 1.0 }) else VerticalAxis.ItemPlacer.count({ 5 }),
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    valueFormatter = labelFormatter(labels),
                    itemPlacer = HorizontalAxis.ItemPlacer.aligned(spacing = { labelSpacing(labels.size) }, addExtremeLabelPadding = true),
                ),
            ),
            modelProducer = producer,
            modifier = modifier,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
        )
    }
}

@Composable
fun LineChart(
    values: List<Double>,
    labels: List<String>,
    color: Color,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Sem dados ainda",
) {
    if (values.size < 2) return EmptyChart(modifier, if (values.isEmpty()) emptyMessage else "Registre mais um para ver a evolução")
    val lo = values.min()
    val hi = values.max()
    val pad = maxOf((hi - lo) * 0.2, if (hi > 20) 1.0 else 0.5)
    val step = niceStep(((hi + pad) - (lo - pad)) / 4)
    val minY = maxOf(0.0, kotlin.math.floor((lo - pad) / step) * step)
    val maxY = kotlin.math.ceil((hi + pad) / step) * step
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(values) { producer.runTransaction { lineSeries { series(values) } } }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(color)),
                            areaFill = LineCartesianLayer.AreaFill.single(
                                Fill(Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent))),
                            ),
                        ),
                    ),
                    rangeProvider = CartesianLayerRangeProvider.fixed(minY = minY, maxY = maxY),
                ),
                startAxis = VerticalAxis.rememberStart(valueFormatter = yFormatter, itemPlacer = VerticalAxis.ItemPlacer.step({ step })),
                bottomAxis = HorizontalAxis.rememberBottom(
                    valueFormatter = labelFormatter(labels),
                    itemPlacer = HorizontalAxis.ItemPlacer.aligned(spacing = { labelSpacing(labels.size) }, addExtremeLabelPadding = true),
                ),
            ),
            modelProducer = producer,
            modifier = modifier,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
        )
    }
}

@Composable
fun WeightChart(
    daily: List<Double>,
    average: List<Double>,
    labels: List<String>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (daily.size < 2) return EmptyChart(modifier, if (daily.isEmpty()) "Sem registros ainda" else "Registre mais um para ver a evolução")
    val all = daily + average
    val lo = all.min()
    val hi = all.max()
    val pad = maxOf((hi - lo) * 0.2, 0.5)
    val step = niceStep(((hi + pad) - (lo - pad)) / 4)
    val minY = maxOf(0.0, kotlin.math.floor((lo - pad) / step) * step)
    val maxY = kotlin.math.ceil((hi + pad) / step) * step
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(daily, average) {
        producer.runTransaction {
            lineSeries {
                series(daily)
                series(average)
            }
        }
    }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(Color.Transparent)),
                            areaFill = null,
                            pointProvider = LineCartesianLayer.PointProvider.single(
                                LineCartesianLayer.Point(
                                    rememberShapeComponent(fill = Fill(color.copy(alpha = 0.55f)), shape = CircleShape),
                                    7.dp,
                                ),
                            ),
                        ),
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(color)),
                            areaFill = LineCartesianLayer.AreaFill.single(
                                Fill(Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent))),
                            ),
                        ),
                    ),
                    rangeProvider = CartesianLayerRangeProvider.fixed(minY = minY, maxY = maxY),
                ),
                startAxis = VerticalAxis.rememberStart(valueFormatter = yFormatter, itemPlacer = VerticalAxis.ItemPlacer.step({ step })),
                bottomAxis = HorizontalAxis.rememberBottom(
                    valueFormatter = labelFormatter(labels),
                    itemPlacer = HorizontalAxis.ItemPlacer.aligned(spacing = { labelSpacing(labels.size) }, addExtremeLabelPadding = true),
                ),
            ),
            modelProducer = producer,
            modifier = modifier,
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
        )
    }
}
