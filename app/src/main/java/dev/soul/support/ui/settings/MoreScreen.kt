package dev.soul.support.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.Tone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    caps: SupportCapabilities,
    onOpenIncidents: () -> Unit,
    onOpenCrashes: () -> Unit,
    onOpenIssues: () -> Unit,
    onOpenBuilds: () -> Unit,
    onOpenMacros: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMyStatus: () -> Unit,
    onOpenThemeEditor: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(
                        "More",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                        modifier = Modifier.semantics { heading() },
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        ) {
            if (caps.hasFullQueue || caps.isSupportDev || caps.canReadTracker) {
                item { SectionHeader("Investigate") }
                if (caps.hasFullQueue) {
                    item {
                        SettingsListRow(title = "Incidents", icon = Icons.Default.WarningAmber, tone = Tone.NOTE, onClick = onOpenIncidents, testTag = "more_incidents_row")
                    }
                }
                if (caps.hasFullQueue || caps.isSupportDev) {
                    item {
                        SettingsListRow(title = "Crashes", icon = Icons.Default.Timeline, tone = Tone.INFO, onClick = onOpenCrashes, testTag = "more_crashes_row")
                    }
                }
                if (caps.canReadTracker) {
                    item {
                        SettingsListRow(title = "Issues", icon = Icons.Default.BugReport, tone = Tone.INFO, onClick = onOpenIssues, testTag = "more_issues_row")
                    }
                }
                if (caps.canViewBuilds) {
                    item {
                        SettingsListRow(title = "Test builds", icon = Icons.Default.Build, tone = Tone.INFO, onClick = onOpenBuilds, testTag = "more_builds_row")
                    }
                }
            }
            item { SectionHeader("Manage") }
            if (caps.canReadLibrary) {
                item { SettingsListRow(title = "Macros", icon = Icons.Default.Bolt, tone = Tone.FROST, onClick = onOpenMacros, testTag = "more_macros_row") }
                item { SettingsListRow(title = "Rules", icon = Icons.Default.Rule, tone = Tone.FROST, onClick = onOpenRules, testTag = "more_rules_row") }
            }
            if (caps.canViewStats) {
                item { SettingsListRow(title = "Statistics", icon = Icons.Default.BarChart, tone = Tone.SUCCESS, onClick = onOpenStats, testTag = "more_stats_row") }
            }
            if (caps.canReadSettings) {
                item { SettingsListRow(title = "Support settings", icon = Icons.Default.Settings, tone = Tone.INFO, onClick = onOpenSettings, testTag = "more_settings_row") }
            }
            if (caps.canAccessMeStatusAndFeed) {
                item { SettingsListRow(title = "My status and notifications", icon = Icons.Default.Person, tone = Tone.INFO, onClick = onOpenMyStatus, testTag = "more_status_row") }
            }
            item {
                SettingsListRow(
                    title = "Theme editor",
                    subtitle = "Colors, AMOLED black, avatars, text size",
                    icon = Icons.Default.Palette,
                    tone = Tone.FROST,
                    onClick = onOpenThemeEditor,
                    testTag = "more_theme_row",
                )
            }
            item {
                SettingsListRow(
                    title = "Account and appearance",
                    subtitle = caps.username,
                    icon = Icons.Default.Person,
                    tone = Tone.NEUTRAL,
                    showDivider = false,
                    onClick = onOpenAccount,
                    testTag = "more_account_row",
                )
            }
        }
    }
}
