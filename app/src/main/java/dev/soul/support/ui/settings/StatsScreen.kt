package dev.soul.support.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.SupportStatsInfo
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.TonalPanel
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Statistics") },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (d, label) ->
                    FilterChip(selected = days == d, onClick = { days = d }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, modifier = Modifier.padding(16.dp))
                stats != null -> {
                    val s = stats!!
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            TonalPanel(tone = Tone.NEUTRAL) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "${s.totalCreated?.toString() ?: "Not reported"} tickets created",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(s.windowLabel, style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                                    if (s.dailyCreated.isNotEmpty()) {
                                        val maxVal = (s.dailyCreated.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                                        val desc = s.dailyCreated.joinToString(", ") { "${it.first}: ${it.second}" }
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(140.dp)
                                                .semantics { contentDescription = "Tickets created per day: $desc" },
                                        ) {
                                            val n = s.dailyCreated.size
                                            val gap = 12f
                                            val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(8f)
                                            s.dailyCreated.forEachIndexed { idx, pair ->
                                                val h = (pair.second.toFloat() / maxVal.toFloat()) * (size.height - 16f)
                                                drawRoundRect(
                                                    color = barColor,
                                                    topLeft = Offset(idx * (barW + gap), size.height - h),
                                                    size = Size(barW, h.coerceAtLeast(4f)),
                                                    cornerRadius = CornerRadius(12f, 12f),
                                                )
                                            }
                                        }
                                    } else {
                                        Text("No daily breakdown returned for this window.", style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
                                    }
                                }
                            }
                        }
                        item {
                            SettingsListRow(
                                title = "Median first reply",
                                subtitle = s.medianFirstReplyMinutes?.let { "$it min" } ?: "No data",
                                icon = Icons.Default.Schedule,
                                tone = Tone.INFO,
                            )
                            SettingsListRow(
                                title = "Median resolution",
                                subtitle = s.medianResolutionMinutes?.let { "$it min" } ?: "No data",
                                icon = Icons.Default.BarChart,
                                tone = Tone.SUCCESS,
                            )
                            if (s.agentCostLabel != null) {
                                SettingsListRow(
                                    title = "Frost usage & spend",
                                    subtitle = s.agentCostLabel,
                                    icon = Icons.Default.SmartToy,
                                    tone = Tone.FROST,
                                    showDivider = false,
                                )
                            }
                        }
                        if (s.categoryBreakdown.isNotEmpty()) {
                            item { SectionHeader("By category (accessible table)") }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    s.categoryBreakdown.forEach { (cat, count) ->
                                        FieldDisplayBox(cat, "$count tickets")
                                    }
                                }
                            }
                        }
                        if (s.projectBreakdown.isNotEmpty()) {
                            item { SectionHeader("By project") }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    s.projectBreakdown.forEach { (proj, count) ->
                                        FieldDisplayBox(proj, "$count tickets")
                                    }
                                }
                            }
                        }
                        item {
                            InfoBanner("Server aggregates use UTC boundaries. Missing values are labeled separately from zero.", Tone.INFO)
                        }
                    }
                }
            }
        }
    }
}
