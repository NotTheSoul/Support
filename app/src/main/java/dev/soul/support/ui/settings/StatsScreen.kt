package dev.soul.support.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.SupportStatsInfo
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.ExpressiveConnectedToggle
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.SupportTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    repository: SupportRepository,
    onBack: () -> Unit,
) {
    var days by remember { mutableIntStateOf(7) }
    var stats by remember { mutableStateOf<SupportStatsInfo?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(days) {
        loading = true
        error = null
        when (val r = repository.getStats(days)) {
            is ApiResult.Ok -> stats = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }

    val barColor = MaterialTheme.colorScheme.primary
    val sem = SupportTheme.colors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        "Statistics",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ExpressiveConnectedToggle(
                items = listOf(7, 30, 90),
                selectedItem = days,
                label = { "$it days" },
                onSelect = { days = it },
                modifier = Modifier.padding(
                    horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                    vertical = 8.dp,
                ),
            )
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(
                    error!!,
                    modifier = Modifier.padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 12.dp),
                )
                stats != null -> {
                    val s = stats!!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                            vertical = 8.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Slate-blue hero metric card matching wireframe Page 19
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(ExpressiveDimens.HeroRadius))
                                    .background(sem.selectedSurface)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = s.totalCreated?.toString() ?: "—",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Tickets created · ${s.windowLabel}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Spacer(Modifier.height(4.dp))
                                if (s.dailyCreated.isNotEmpty()) {
                                    val maxVal = (s.dailyCreated.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                                    val desc = s.dailyCreated.joinToString(", ") { "${it.first}: ${it.second}" }
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                            .semantics { contentDescription = "Tickets created per day: $desc" },
                                    ) {
                                        val n = s.dailyCreated.size
                                        val gap = 10f
                                        val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(6f)
                                        s.dailyCreated.forEachIndexed { idx, pair ->
                                            val h = (pair.second.toFloat() / maxVal.toFloat()) * (size.height - 12f)
                                            drawRoundRect(
                                                color = barColor,
                                                topLeft = Offset(idx * (barW + gap), size.height - h),
                                                size = Size(barW, h.coerceAtLeast(4f)),
                                                cornerRadius = CornerRadius(12f, 12f),
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        "Daily breakdown unavailable.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = sem.mutedInk,
                                    )
                                }
                            }
                        }

                        // Grouped median metric rows
                        item {
                            val rowCount = if (s.agentCostLabel != null) 3 else 2
                            Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                                SettingsListRow(
                                    title = "Median first reply",
                                    subtitle = s.medianFirstReplyMinutes?.let { "$it min" } ?: "No data",
                                    icon = Icons.Default.Schedule,
                                    tone = Tone.INFO,
                                    groupIndex = 0,
                                    groupCount = rowCount,
                                )
                                SettingsListRow(
                                    title = "Median resolution",
                                    subtitle = s.medianResolutionMinutes?.let { "$it min" } ?: "No data",
                                    icon = Icons.Default.BarChart,
                                    tone = Tone.SUCCESS,
                                    groupIndex = 1,
                                    groupCount = rowCount,
                                )
                                if (s.agentCostLabel != null) {
                                    SettingsListRow(
                                        title = "Frost usage & spend",
                                        subtitle = s.agentCostLabel,
                                        icon = Icons.Default.SmartToy,
                                        tone = Tone.FROST,
                                        groupIndex = 2,
                                        groupCount = rowCount,
                                    )
                                }
                            }
                        }

                        if (s.categoryBreakdown.isNotEmpty()) {
                            item {
                                SectionHeader("Tickets by category")
                                BreakdownBarCard(items = s.categoryBreakdown)
                            }
                        }

                        if (s.projectBreakdown.isNotEmpty()) {
                            item {
                                SectionHeader("By project")
                                BreakdownBarCard(items = s.projectBreakdown)
                            }
                        }

                        item {
                            InfoBanner(
                                "Server aggregates use UTC boundaries. Missing values are labeled separately from zero.",
                                Tone.INFO,
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownBarCard(items: List<Pair<String, Int>>) {
    val maxVal = (items.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.background
    val fillColor = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
            .background(SupportTheme.colors.surfaceAlt)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.forEach { (label, count) ->
            val fraction = (count.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(fillColor),
                    )
                }
            }
        }
    }
}
