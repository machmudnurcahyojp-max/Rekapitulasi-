package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.CleaningType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TypeDaiColor
import com.example.ui.theme.TypeKaniColor
import com.example.ui.theme.TypeShonColor
import java.util.Locale
import kotlin.math.ceil

data class ChartBarPoint(
    val shortLabel: String,
    val fullLabel: String,
    val dai: Int,
    val shon: Int,
    val kani: Int
) {
    val total: Int get() = dai + shon + kani
}

@Composable
fun StatisticsScreen(
    snapshot: HousekeepingUiSnapshot,
    onShiftMonth: (Int) -> Unit,
    onSetStatsMode: (StatsMode) -> Unit,
    onSelectDateAndJump: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthLogs = remember(snapshot.logs, snapshot.selectedMonthKey) {
        snapshot.logs.filter { it.monthKey == snapshot.selectedMonthKey }
    }
    val monthlyRecap = remember(snapshot.logs, snapshot.selectedMonthKey) {
        HousekeepingViewModel.computeMonthlyRecap(snapshot.logs, snapshot.selectedMonthKey)
    }
    val dailyRecapsInMonth = remember(monthLogs) {
        HousekeepingViewModel.computeDailyRecaps(monthLogs)
    }
    val allMonthlyRecaps = remember(snapshot.logs) {
        HousekeepingViewModel.computeAllMonthlyRecaps(snapshot.logs)
    }

    val chartPoints = remember(snapshot.statsMode, dailyRecapsInMonth, allMonthlyRecaps) {
        if (snapshot.statsMode == StatsMode.DAILY_TREND) {
            dailyRecapsInMonth.map { recap ->
                ChartBarPoint(
                    shortLabel = recap.dateKey.takeLast(2),
                    fullLabel = HousekeepingViewModel.formatDisplayDate(recap.dateKey),
                    dai = recap.daiRooms,
                    shon = recap.shonRooms,
                    kani = recap.kaniRooms
                )
            }
        } else {
            allMonthlyRecaps.map { m ->
                ChartBarPoint(
                    shortLabel = m.monthKey.takeLast(2) + "/" + m.monthKey.substring(2, 4),
                    fullLabel = HousekeepingViewModel.formatDisplayMonth(m.monthKey),
                    dai = m.daiRooms,
                    shon = m.shonRooms,
                    kani = m.kaniRooms
                )
            }
        }
    }

    var selectedBarIndex by remember(chartPoints) {
        mutableIntStateOf((chartPoints.size - 1).coerceAtLeast(0))
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header & Mode Switcher (Harian vs Bulanan)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Grafik & Rekap Statistik",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        StatsMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = snapshot.statsMode == mode,
                                onClick = { onSetStatsMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = StatsMode.entries.size
                                ),
                                modifier = Modifier.testTag("stats_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }

            // 2. Month Selector (always helpful for Monthly Summary & Daily Trend in Month)
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        IconButton(
                            onClick = { onShiftMonth(-1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Bulan sebelumnya"
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = HousekeepingViewModel.formatDisplayMonth(snapshot.selectedMonthKey),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { onShiftMonth(1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Bulan berikutnya"
                            )
                        }
                    }
                }
            }

            // 3. Monthly KPI Cards
            item {
                val rangeLabel = remember(snapshot.selectedMonthKey) {
                    HousekeepingViewModel.formatMonthRangeLabel(snapshot.selectedMonthKey)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiCard(
                        title = "Total Keseluruhan ($rangeLabel)",
                        value = monthlyRecap.totalRooms.toString(),
                        subtitle = "${monthlyRecap.activeDays} hari kerja • ダイ ${monthlyRecap.daiRooms} / ション ${monthlyRecap.shonRooms} / 簡易 ${monthlyRecap.kaniRooms}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Rata-rata / Hari",
                        value = String.format(Locale.US, "%.1f", monthlyRecap.avgPerActiveDay),
                        subtitle = "Pembersih: ${snapshot.cleanerName}",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Stacked Bar Chart Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (snapshot.statsMode == StatsMode.DAILY_TREND) {
                                        "Grafik Jumlah Kamar Harian"
                                    } else {
                                        "Grafik Perbandingan Bulanan"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        // Legend
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ChartLegendItem(label = CleaningType.DAI.jpLabel, color = TypeDaiColor)
                            ChartLegendItem(label = CleaningType.SHON.jpLabel, color = TypeShonColor)
                            ChartLegendItem(label = CleaningType.KANI.jpLabel, color = TypeKaniColor)
                        }

                        if (chartPoints.isEmpty()) {
                            EmptyChartPlaceholder(
                                text = "Belum ada data statistik untuk periode ini. Mulai catat kamar di tab Harian."
                            )
                        } else {
                            val clampedIndex = selectedBarIndex.coerceIn(0, chartPoints.lastIndex)
                            val focused = chartPoints[clampedIndex]

                            // Selected Bar Tooltip Banner
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = focused.fullLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "ダイ ${focused.dai} • ション ${focused.shon} • 簡易 ${focused.kani}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${focused.total} kmr",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            StackedBarChartCanvas(
                                points = chartPoints,
                                selectedIndex = clampedIndex,
                                onSelectIndex = { selectedBarIndex = it }
                            )
                        }
                    }
                }
            }

            // 5. Donut Proportion Chart Card (ダイ, ション, 簡易)
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Proporsi Jenis Pembersihan (${HousekeepingViewModel.formatDisplayMonth(snapshot.selectedMonthKey)})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (monthlyRecap.totalRooms == 0) {
                            EmptyChartPlaceholder(
                                text = "Belum ada kamar tercatat di bulan ini."
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                DonutChartCanvas(
                                    dai = monthlyRecap.daiRooms,
                                    shon = monthlyRecap.shonRooms,
                                    kani = monthlyRecap.kaniRooms,
                                    modifier = Modifier.size(136.dp)
                                )

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ProportionRow(
                                        type = CleaningType.DAI,
                                        count = monthlyRecap.daiRooms,
                                        total = monthlyRecap.totalRooms
                                    )
                                    ProportionRow(
                                        type = CleaningType.SHON,
                                        count = monthlyRecap.shonRooms,
                                        total = monthlyRecap.totalRooms
                                    )
                                    ProportionRow(
                                        type = CleaningType.KANI,
                                        count = monthlyRecap.kaniRooms,
                                        total = monthlyRecap.totalRooms
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Monthly Daily Recap Table
            item {
                Text(
                    text = "Rekap Harian Bulan Ini (${dailyRecapsInMonth.size} hari)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (dailyRecapsInMonth.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada rekap harian pada bulan ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(items = dailyRecapsInMonth.reversed(), key = { it.dateKey }) { recap ->
                    Surface(
                        onClick = { onSelectDateAndJump(recap.dateKey) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column {
                                Text(
                                    text = HousekeepingViewModel.formatDisplayDate(recap.dateKey),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ダイ ${recap.daiRooms}  •  ション ${recap.shonRooms}  •  簡易 ${recap.kaniRooms}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${recap.totalRooms} kmr",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyChartPlaceholder(text: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Analytics,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StackedBarChartCanvas(
    points: List<ChartBarPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val maxVal = remember(points) {
        val peak = points.maxOfOrNull { it.total } ?: 1
        ceil(peak.coerceAtLeast(4) / 4.0).toInt() * 4
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val barSlotWidth = 44.dp
    val totalWidth = (barSlotWidth * points.size).coerceAtLeast(300.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.width(totalWidth)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isNotEmpty()) {
                                    val slotW = size.width / points.size.toFloat()
                                    val tapped = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                                    onSelectIndex(tapped)
                                }
                            }
                        }
                ) {
                    val slotW = size.width / points.size.toFloat()
                    val barW = (slotW * 0.52f).coerceIn(14f, 44f)
                    val topPad = 14f
                    val chartH = size.height - topPad

                    // Horizontal guide lines
                    for (step in 0..4) {
                        val y = topPad + chartH * (step / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                    }

                    points.forEachIndexed { idx, pt ->
                        val left = idx * slotW + (slotW - barW) / 2f
                        if (idx == selectedIndex) {
                            drawRoundRect(
                                color = highlightBg,
                                topLeft = Offset(idx * slotW + 2f, 0f),
                                size = Size(slotW - 4f, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }

                        var currentBottom = size.height
                        val segments = listOf(
                            pt.dai to TypeDaiColor,
                            pt.shon to TypeShonColor,
                            pt.kani to TypeKaniColor
                        )
                        segments.forEach { (value, segColor) ->
                            if (value > 0) {
                                val segH = (value.toFloat() / maxVal.toFloat()) * chartH
                                val top = (currentBottom - segH).coerceAtLeast(topPad)
                                drawRoundRect(
                                    color = segColor,
                                    topLeft = Offset(left, top),
                                    size = Size(barW, (currentBottom - top).coerceAtLeast(2f)),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                                currentBottom = top
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    points.forEachIndexed { idx, pt ->
                        Text(
                            text = pt.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (idx == selectedIndex) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutChartCanvas(
    dai: Int,
    shon: Int,
    kani: Int,
    modifier: Modifier = Modifier
) {
    val total = (dai + shon + kani).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.minDimension * 0.22f
            val inset = strokeW / 2f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW)
            )

            var startAngle = -90f
            val slices = listOf(
                dai to TypeDaiColor,
                shon to TypeShonColor,
                kani to TypeKaniColor
            )
            slices.forEach { (value, color) ->
                if (value > 0) {
                    val sweep = (value.toFloat() / total.toFloat()) * 360f
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = (dai + shon + kani).toString(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "kamar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProportionRow(
    type: CleaningType,
    count: Int,
    total: Int
) {
    val pct = if (total > 0) (count * 100f / total) else 0f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = type.containerColor
            ) {
                Text(
                    text = type.jpLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = type.accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$count kmr",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = String.format(Locale.US, "%.0f%%", pct),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = type.accentColor
        )
    }
}
