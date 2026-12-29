package dev.soul.support.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.soul.support.R
import dev.soul.support.core.model.FieldPatch
import dev.soul.support.core.model.MyStatusInfo
import dev.soul.support.core.model.NotificationPreferences
import dev.soul.support.core.model.OAuthGrantInfo
import dev.soul.support.core.model.PublicNameValidator
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.network.ApiResult
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SectionHeader
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.AppearanceMode
import dev.soul.support.ui.theme.SupportTheme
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
        if (nr is ApiResult.Ok) publicName = nr.value.shownName
    }
    LaunchedEffect(Unit) { load(forceRefresh = false) }

    val nameError = remember(publicName) {
        when (val result = PublicNameValidator.validate(publicName)) {
            is PublicNameValidator.ValidationResult.Invalid -> result.reason
            else -> null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("My status") },
            )
        },
    ) { padding ->
        val st = status
        if (st == null) {
            SkeletonTicketList(count = 4, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusBadge(if (st.awayUntil != null) "Away" else "Available", if (st.awayUntil != null) Tone.NOTE else Tone.SUCCESS)
                OutlinedTextField(
                    value = publicName,
                    onValueChange = { publicName = it },
                    label = { Text("Name players see") },
                    isError = nameError != null,
                    supportingText = { if (nameError != null) Text(nameError) else Text("Max 32 characters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !away, onClick = { away = false }, label = { Text("Available") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = away, onClick = { away = true }, label = { Text("Away") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                if (away) {
                    OutlinedTextField(value = awayHours, onValueChange = { awayHours = it.filter(Char::isDigit) }, label = { Text("Return in (hours)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = awayNote, onValueChange = { awayNote = it }, label = { Text("Team note") }, modifier = Modifier.fillMaxWidth())
                    InfoBanner("Going away returns your ${st.claims} claim(s) to Up for grabs now. Assigned work stays with you.", Tone.NOTE)
                }
                PrimaryPillButton(
                    text = if (saving) "Saving…" else if (away) "Confirm away" else "Save status",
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
                SettingsListRow("Notifications", "Categories and live update status", Icons.Default.Notifications, Tone.INFO, onClick = onOpenNotifications)
                SettingsListRow("Account", "Appearance, connected clients, sign out", Icons.Default.Person, Tone.NEUTRAL, showDivider = false, onClick = onOpenAccount)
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
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Notifications") },
            )
        },
    ) { padding ->
        val p = prefs
        if (p == null) {
            SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    tone = Tone.NEUTRAL,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        }
                    },
                )
                SectionHeader("Notify me about")
                PrefToggle("Assigned tickets", p.assigned) { prefs = p.copy(assigned = it) }
                PrefToggle("Replies and mentions", p.ownerReply) { prefs = p.copy(ownerReply = it, mention = it) }
                PrefToggle("New tickets", p.newTicketEnabled) { prefs = p.copy(newTicketEnabled = it) }
                PrefToggle("Escalations", p.escalation) { prefs = p.copy(escalation = it) }
                PrefToggle("Release warnings", p.releaseWarning) { prefs = p.copy(releaseWarning = it) }
                PrefToggle("Overdue reminders", p.overdue) { prefs = p.copy(overdue = it) }
                PrefToggle("Build and issue results", p.testBuildResult) { prefs = p.copy(testBuildResult = it, issueAlert = it) }
                PrimaryPillButton(
                    text = if (saving) "Saving…" else "Save preferences",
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
            }
        }
    }
}

@Composable
private fun PrefToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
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
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Account") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FieldDisplayBox("Signed in as", caps.username)
            FieldDisplayBox("Environment", "${environment.label} · ${environment.host}")
            SectionHeader("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == appearanceMode,
                        onClick = { onSetAppearance(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("appearance_chip_${mode.name.lowercase()}"),
                    )
                }
            }
            SettingsListRow(
                title = "Customize full theme",
                subtitle = "Colors, AMOLED black, avatars, bubble shape, text size",
                icon = Icons.Default.Palette,
                tone = Tone.FROST,
                onClick = onOpenThemeEditor,
                testTag = "account_customize_theme_row",
            )
            SectionHeader("Connected clients")
            if (grants.isEmpty()) {
                Text("No connected external clients.", style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
            } else {
                grants.forEach { g ->
                    SettingsListRow(
                        title = g.clientName,
                        subtitle = "${if (g.readOnly) "Read only" else "Read & write"} · ${g.areas.joinToString(", ").ifBlank { g.scope }}",
                        icon = Icons.Default.Devices,
                        tone = Tone.INFO,
                        onClick = { revokeTarget = g },
                    )
                }
            }
            SecondaryPillButton(
                text = "Sign out",
                onClick = onSignOut,
                testTag = "account_sign_out_button",
                modifier = Modifier.fillMaxWidth(),
            )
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
