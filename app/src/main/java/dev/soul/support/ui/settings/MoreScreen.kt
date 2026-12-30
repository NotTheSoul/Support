package dev.soul.support.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ScallopInitialsBadge
import dev.soul.support.ui.theme.SupportTheme

private data class MoreRowSpec(
    val title: String,
    val icon: ImageVector,
    val tone: Tone,
    val testTag: String,
    val onClick: () -> Unit,
)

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
    debugModeEnabled: Boolean = false,
    onOpenDebug: () -> Unit = {},
) {
    val investigateRows = buildList {
        if (caps.hasFullQueue) add(MoreRowSpec("Incidents", Icons.Default.WarningAmber, Tone.NEUTRAL, "more_incidents_row", onOpenIncidents))
        if (caps.hasFullQueue || caps.isSupportDev) add(MoreRowSpec("Crashes", Icons.Default.Timeline, Tone.NEUTRAL, "more_crashes_row", onOpenCrashes))
        if (caps.canReadTracker) add(MoreRowSpec("Issues", Icons.Default.BugReport, Tone.NEUTRAL, "more_issues_row", onOpenIssues))
        if (caps.canViewBuilds) add(MoreRowSpec("Test builds", Icons.Default.Build, Tone.NEUTRAL, "more_builds_row", onOpenBuilds))
    }
    val manageRows = buildList {
        if (caps.canReadLibrary) {
            add(MoreRowSpec("Macros", Icons.Default.Bolt, Tone.NEUTRAL, "more_macros_row", onOpenMacros))
            add(MoreRowSpec("Rules", Icons.Default.Rule, Tone.NEUTRAL, "more_rules_row", onOpenRules))
        }
        if (caps.canViewStats) add(MoreRowSpec("Statistics", Icons.Default.BarChart, Tone.NEUTRAL, "more_stats_row", onOpenStats))
        if (caps.canReadSettings) add(MoreRowSpec("Support settings", Icons.Default.Settings, Tone.NEUTRAL, "more_settings_row", onOpenSettings))
        if (debugModeEnabled) add(MoreRowSpec("Debug & logs", Icons.Default.BugReport, Tone.FROST, "more_debug_row", onOpenDebug))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "More",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Hero scalloped profile card (matches wireframe Page 12)
            item(key = "more_profile_hero") {
                Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(SupportTheme.colors.selectedSurface)
                            .clickable(role = Role.Button) {
                                if (caps.canAccessMeStatusAndFeed) onOpenMyStatus() else onOpenAccount()
                            }
                            .testTag("more_profile_card")
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ScallopInitialsBadge(
                            name = caps.username,
                            backgroundColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            sizeDp = 52.dp,
                            showStatusDot = true,
                            statusDotColor = SupportTheme.colors.successInk,
                            dotBorderColor = SupportTheme.colors.selectedSurface,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = caps.username,
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (caps.canAccessMeStatusAndFeed) "Status, profile & notifications" else "Account & environment",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = SupportTheme.colors.mutedInk,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SupportTheme.colors.mutedInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // Side-by-side connected quick action tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                    ) {
                        QuickMoreTile(
                            title = if (caps.canAccessMeStatusAndFeed) "Status" else "Account",
                            icon = Icons.Default.Notifications,
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
                            testTag = "more_status_row",
                            onClick = { if (caps.canAccessMeStatusAndFeed) onOpenMyStatus() else onOpenAccount() },
                            modifier = Modifier.weight(1f),
                        )
                        QuickMoreTile(
                            title = "Appearance",
                            icon = Icons.Default.Palette,
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 22.dp),
                            testTag = "more_theme_row",
                            onClick = onOpenThemeEditor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (investigateRows.isNotEmpty()) {
                item(key = "more_investigate") {
                    Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                        SectionHeader("Investigate")
                        Spacer(Modifier.height(2.dp))
                        investigateRows.forEachIndexed { idx, row ->
                            SettingsListRow(
                                title = row.title,
                                icon = row.icon,
                                tone = row.tone,
                                groupIndex = idx,
                                groupCount = investigateRows.size,
                                onClick = row.onClick,
                                testTag = row.testTag,
                            )
                        }
                    }
                }
            }

            if (manageRows.isNotEmpty()) {
                item(key = "more_manage") {
                    Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                        SectionHeader("Manage")
                        Spacer(Modifier.height(2.dp))
                        manageRows.forEachIndexed { idx, row ->
                            SettingsListRow(
                                title = row.title,
                                icon = row.icon,
                                tone = row.tone,
                                groupIndex = idx,
                                groupCount = manageRows.size,
                                onClick = row.onClick,
                                testTag = row.testTag,
                            )
                        }
                    }
                }
            }

            item(key = "more_account") {
                Spacer(Modifier.height(2.dp))
                SettingsListRow(
                    title = "Account and sign out",
                    subtitle = caps.username,
                    icon = Icons.Default.Settings,
                    tone = Tone.NEUTRAL,
                    groupIndex = 0,
                    groupCount = 1,
                    onClick = onOpenAccount,
                    testTag = "more_account_row",
                )
            }
        }
    }
}

@Composable
private fun QuickMoreTile(
    title: String,
    icon: ImageVector,
    shape: RoundedCornerShape,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(SupportTheme.colors.surfaceAlt)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
