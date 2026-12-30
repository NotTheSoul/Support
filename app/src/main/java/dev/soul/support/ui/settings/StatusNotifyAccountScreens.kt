package dev.soul.support.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.soul.support.R
import dev.soul.support.core.model.FieldPatch
import dev.soul.support.core.model.OAuthGrantInfo
import dev.soul.support.core.model.PublicNameValidator
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.network.ApiResult
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.ExpressiveConnectedToggle
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.ExpressiveIconCircle
import dev.soul.support.ui.theme.ScallopInitialsBadge
import dev.soul.support.ui.theme.SupportTheme
import dev.soul.support.ui.theme.expressiveGroupShape
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyStatusScreen(
    repository: SupportRepository,
    onBack: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccount: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(repository.peekMyStatus()) }
    var publicName by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var away by remember { mutableStateOf(status?.awayUntil != null) }
    var awayHours by remember { mutableStateOf("16") }
    var awayNote by remember { mutableStateOf(status?.awayNote.orEmpty()) }
    var saving by remember { mutableStateOf(false) }

    suspend fun load(forceRefresh: Boolean = false) {
        val sr = repository.getMyStatus(forceRefresh = forceRefresh)
        if (sr is ApiResult.Ok) {
            status = sr.value
            away = sr.value.awayUntil != null
            awayNote = sr.value.awayNote.orEmpty()
        }
        val nr = repository.getMyPublicName()
        if (nr is ApiResult.Ok) {
            publicName = nr.value.shownName
            accountName = nr.value.accountName
        }
    }
    LaunchedEffect(Unit) { load(forceRefresh = false) }

    val nameError = remember(publicName) {
        when (val result = PublicNameValidator.validate(publicName)) {
            is PublicNameValidator.ValidationResult.Invalid -> result.reason
            else -> null
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = SupportTheme.colors.surfaceAlt,
        unfocusedContainerColor = SupportTheme.colors.surfaceAlt,
        errorContainerColor = SupportTheme.colors.dangerSurface,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = SupportTheme.colors.mutedInk,
    )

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
                        "My status",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        },
    ) { padding ->
        val st = status
        if (st == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else {
            val isAwayNow = st.awayUntil != null
            val displayLabel = publicName.trim().ifBlank { accountName.ifBlank { "Staff" } }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Scalloped avatar hero card matching wireframe Page 21
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ExpressiveDimens.HeroRadius))
                        .background(SupportTheme.colors.selectedSurface)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ScallopInitialsBadge(
                        name = displayLabel,
                        backgroundColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        sizeDp = 54.dp,
                        showStatusDot = true,
                        statusDotColor = if (isAwayNow) SupportTheme.colors.noteInk else SupportTheme.colors.successInk,
                        dotBorderColor = SupportTheme.colors.selectedSurface,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${accountName.ifBlank { "${st.claims} of ${st.maxClaims} claims" }} ·",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SupportTheme.colors.mutedInk,
                            )
                            StatusBadge(
                                text = if (isAwayNow) "Away" else "Available",
                                tone = if (isAwayNow) Tone.NOTE else Tone.SUCCESS,
                                compact = true,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader("Public profile")
                    TextField(
                        value = publicName,
                        onValueChange = { publicName = it },
                        label = { Text("Name players see") },
                        isError = nameError != null,
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = nameError ?: "Maximum 32 characters",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (nameError != null) SupportTheme.colors.dangerInk else SupportTheme.colors.mutedInk,
                        )
                        Text(
                            text = "${publicName.length}/32",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = SupportTheme.colors.mutedInk,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader("Availability")
                    ExpressiveConnectedToggle(
                        items = listOf(false, true),
                        selectedItem = away,
                        label = { if (it) "Away" else "Available" },
                        onSelect = { away = it },
                    )
                }

                if (away) {
                    TextField(
                        value = awayHours,
                        onValueChange = { awayHours = it.filter(Char::isDigit) },
                        label = { Text("Return in (hours)") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        value = awayNote,
                        onValueChange = { awayNote = it },
                        label = { Text("Team note") },
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfoBanner(
                        "Going away returns your ${st.claims} claim(s) to Up for grabs now. Assigned work stays with you.",
                        Tone.NOTE,
                    )
                }

                PrimaryPillButton(
                    text = if (saving) "Saving…" else if (away) "Confirm away" else "Save status",
                    icon = Icons.Default.Check,
                    enabled = !saving && nameError == null,
                    onClick = {
                        scope.launch {
                            saving = true
                            val nameRes = repository.putMyPublicName(publicName.trim().ifBlank { null })
                            val statusRes = repository.putMyStatus(
                                awayUntil = if (away) FieldPatch.Set(Instant.now().plusSeconds((awayHours.toLongOrNull() ?: 16L) * 3600L)) else FieldPatch.Clear,
                                awayNote = if (away && awayNote.isNotBlank()) FieldPatch.Set(awayNote.trim()) else FieldPatch.Clear,
                            )
                            if (nameRes is ApiResult.Ok && statusRes is ApiResult.Ok) {
                                onShowMessage("Status saved.")
                                load()
                            } else {
                                onShowMessage((statusRes as? ApiResult.Err)?.message ?: (nameRes as? ApiResult.Err)?.message ?: "Failed to save.")
                            }
                            saving = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Column {
                    SectionHeader("Preferences")
                    Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                        SettingsListRow(
                            title = "Notifications",
                            subtitle = "Categories and live update status",
                            icon = Icons.Default.Notifications,
                            tone = Tone.INFO,
                            groupIndex = 0,
                            groupCount = 2,
                            onClick = onOpenNotifications,
                        )
                        SettingsListRow(
                            title = "Account",
                            subtitle = "Appearance, connected clients and sign out",
                            icon = Icons.Default.Person,
                            tone = Tone.INFO,
                            groupIndex = 1,
                            groupCount = 2,
                            onClick = onOpenAccount,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(repository.peekMyStatus()?.notify) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val r = repository.getMyStatus(forceRefresh = false)
        if (r is ApiResult.Ok) prefs = r.value.notify
    }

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
                        "Notifications",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        },
    ) { padding ->
        val p = prefs
        if (p == null) {
            SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoBanner(
                    title = "Foreground-only updates",
                    text = stringResource(R.string.notification_foreground_note),
                    tone = Tone.INFO,
                )
                SettingsListRow(
                    title = "Device notification settings",
                    subtitle = "Open Android settings",
                    icon = Icons.Default.Notifications,
                    tone = Tone.INFO,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    },
                )
                Column {
                    SectionHeader("Notify me about")
                    val toggles = listOf(
                        Triple("Assigned tickets", p.assigned) { v: Boolean -> prefs = p.copy(assigned = v) },
                        Triple("Replies and mentions", p.ownerReply) { v: Boolean -> prefs = p.copy(ownerReply = v, mention = v) },
                        Triple("New tickets", p.newTicketEnabled) { v: Boolean -> prefs = p.copy(newTicketEnabled = v) },
                        Triple("Escalations", p.escalation) { v: Boolean -> prefs = p.copy(escalation = v) },
                        Triple("Release warnings", p.releaseWarning) { v: Boolean -> prefs = p.copy(releaseWarning = v) },
                        Triple("Overdue reminders", p.overdue) { v: Boolean -> prefs = p.copy(overdue = v) },
                        Triple("Build and issue results", p.testBuildResult) { v: Boolean -> prefs = p.copy(testBuildResult = v, issueAlert = v) },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                        toggles.forEachIndexed { idx, (label, checked, onChange) ->
                            PrefToggleRow(
                                label = label,
                                checked = checked,
                                onChange = onChange,
                                groupIndex = idx,
                                groupCount = toggles.size,
                            )
                        }
                    }
                }
                PrimaryPillButton(
                    text = if (saving) "Saving…" else "Save preferences",
                    icon = Icons.Default.Check,
                    enabled = !saving,
                    onClick = {
                        scope.launch {
                            saving = true
                            when (val r = repository.putMyStatus(notify = p)) {
                                is ApiResult.Ok -> onShowMessage("Notification preferences saved.")
                                is ApiResult.Err -> onShowMessage(r.message)
                            }
                            saving = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    groupIndex: Int,
    groupCount: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(expressiveGroupShape(groupIndex, groupCount))
            .background(SupportTheme.colors.surfaceAlt)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    environment: BackendEnvironment,
    appearanceMode: AppearanceMode,
    onSetAppearance: (AppearanceMode) -> Unit,
    onOpenThemeEditor: () -> Unit,
    debugModeEnabled: Boolean = false,
    debugOverlayEnabled: Boolean = false,
    onSetDebugMode: (Boolean) -> Unit = {},
    onSetDebugOverlay: (Boolean) -> Unit = {},
    onOpenDebug: () -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var grants by remember { mutableStateOf<List<OAuthGrantInfo>>(emptyList()) }
    var revokeTarget by remember { mutableStateOf<OAuthGrantInfo?>(null) }

    suspend fun loadGrants() {
        val r = repository.listOAuthGrants()
        if (r is ApiResult.Ok) grants = r.value
    }
    LaunchedEffect(Unit) { loadGrants() }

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
                        "Account",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Scalloped hero identity card matching wireframe Page 23
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.HeroRadius))
                    .background(SupportTheme.colors.selectedSurface)
                    .padding(18.dp),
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Signed in as",
                        style = MaterialTheme.typography.labelMedium,
                        color = SupportTheme.colors.mutedInk,
                    )
                    Text(
                        caps.username,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                    .background(SupportTheme.colors.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "Environment",
                    style = MaterialTheme.typography.labelMedium,
                    color = SupportTheme.colors.mutedInk,
                )
                Text(
                    "${environment.label} · ${environment.host}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("Appearance")
                ExpressiveConnectedToggle(
                    items = AppearanceMode.entries,
                    selectedItem = appearanceMode,
                    label = { it.label },
                    onSelect = onSetAppearance,
                    testTagPrefix = "appearance_chip",
                )
                SettingsListRow(
                    title = "Customize full theme",
                    subtitle = "Colors, AMOLED black, avatars and text size",
                    icon = Icons.Default.Palette,
                    tone = Tone.FROST,
                    onClick = onOpenThemeEditor,
                    testTag = "account_customize_theme_row",
                )
            }

            Column {
                SectionHeader("Developer & debug")
                Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                    val rowCount = if (debugModeEnabled) 3 else 2
                    PrefToggleRow(
                        label = "Debug tools & logcat",
                        checked = debugModeEnabled,
                        onChange = onSetDebugMode,
                        groupIndex = 0,
                        groupCount = rowCount,
                    )
                    PrefToggleRow(
                        label = "On-screen F3 debug overlay",
                        checked = debugOverlayEnabled,
                        onChange = onSetDebugOverlay,
                        groupIndex = 1,
                        groupCount = rowCount,
                    )
                    if (debugModeEnabled) {
                        SettingsListRow(
                            title = "Open debug & logs",
                            subtitle = "Performance, memory, logcat & Pastes.dev upload",
                            icon = Icons.Default.BugReport,
                            tone = Tone.INFO,
                            groupIndex = 2,
                            groupCount = 3,
                            onClick = onOpenDebug,
                            testTag = "account_open_debug_row",
                        )
                    }
                }
            }

            Column {
                SectionHeader("Connected clients")
                if (grants.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(ExpressiveDimens.GroupOuterRadius))
                            .background(SupportTheme.colors.surfaceAlt)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExpressiveIconCircle(
                            icon = Icons.Default.Devices,
                            backgroundColor = SupportTheme.colors.selectedSurface,
                            iconTint = MaterialTheme.colorScheme.primary,
                            sizeDp = 38.dp,
                            iconSizeDp = 19.dp,
                        )
                        Text(
                            "No connected external clients",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                        grants.forEachIndexed { idx, g ->
                            SettingsListRow(
                                title = g.clientName,
                                subtitle = "${if (g.readOnly) "Read only" else "Read & write"} · ${g.areas.joinToString(", ").ifBlank { g.scope }}",
                                icon = Icons.Default.Devices,
                                tone = Tone.INFO,
                                groupIndex = idx,
                                groupCount = grants.size,
                                onClick = { revokeTarget = g },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            SecondaryPillButton(
                text = "Sign out",
                icon = Icons.AutoMirrored.Filled.Logout,
                onClick = onSignOut,
                testTag = "account_sign_out_button",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    val target = revokeTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
            title = { Text("Revoke ${target.clientName}?") },
            text = { Text("This disconnects the external client immediately without affecting your Android app session.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.revokeOAuthGrant(target.id)) {
                            is ApiResult.Ok -> { onShowMessage("Client revoked."); loadGrants() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        revokeTarget = null
                    }
                }) { Text("Revoke", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { revokeTarget = null }) { Text("Cancel") } },
        )
    }
}
