package dev.soul.support.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.KbArticleInfo
import dev.soul.support.core.model.ProjectConfigInfo
import dev.soul.support.core.model.ReleaseNoteInfo
import dev.soul.support.core.model.SettingsHistoryEntry
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsIndexScreen(
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onOpenTab: (String) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Support settings") },
            )
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
            item { SettingsListRow("Agent", "Modes and overrides", Icons.Default.SmartToy, Tone.FROST, onClick = { onOpenTab("agent") }) }
            item { SettingsListRow("Limits and safety", "Caps, spend, and trusted sites", Icons.Default.Shield, Tone.INFO, onClick = { onOpenTab("limits") }) }
            item { SettingsListRow("Rollout", "Canary, personas, and regression", Icons.Default.RocketLaunch, Tone.INFO, onClick = { onOpenTab("rollout") }) }
            item { SettingsListRow("Projects", "Maintainers, repositories, and releases", Icons.Default.Folder, Tone.INFO, onClick = { onOpenTab("projects") }) }
            item { SettingsListRow("Knowledge", "Coverage and gaps", Icons.Default.Book, Tone.INFO, onClick = { onOpenTab("knowledge") }) }
            item { SettingsListRow("Release notes", "Changelogs from release tags", Icons.Default.NewReleases, Tone.INFO, onClick = { onOpenTab("release_notes") }) }
            item { SettingsListRow("Discord", "Panel, pointer, and examples", Icons.Default.Chat, Tone.INFO, onClick = { onOpenTab("discord") }) }
            item { SettingsListRow("History", "Settings changes and audit reasons", Icons.Default.History, Tone.NEUTRAL, showDivider = false, onClick = { onOpenTab("history") }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDetailScreen(
    tab: String,
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val title = when (tab) {
        "agent" -> "Agent modes"
        "limits" -> "Limits and safety"
        "rollout" -> "Rollout"
        "projects" -> "Projects"
        "knowledge" -> "Knowledge"
        "release_notes" -> "Release notes"
        "discord" -> "Discord"
        "history" -> "Change history"
        else -> "Settings"
    }

    var rawJson by remember(tab) { mutableStateOf<String?>(null) }
    var projects by remember { mutableStateOf<List<ProjectConfigInfo>>(emptyList()) }
    var articles by remember { mutableStateOf<List<KbArticleInfo>>(emptyList()) }
    var notes by remember { mutableStateOf<List<ReleaseNoteInfo>>(emptyList()) }
    var history by remember { mutableStateOf<List<SettingsHistoryEntry>>(emptyList()) }
    var loading by remember(tab) { mutableStateOf(true) }
    var error by remember(tab) { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        error = null
        when (tab) {
            "agent" -> when (val r = repository.getRawJson { it.getAgentSettings() }) {
                is ApiResult.Ok -> rawJson = r.value
                is ApiResult.Err -> error = r.message
            }
            "limits" -> when (val r = repository.getRawJson { it.getWaits() }) {
                is ApiResult.Ok -> rawJson = r.value
                is ApiResult.Err -> error = r.message
            }
            "rollout" -> when (val r = repository.getRawJson { it.getCanary() }) {
                is ApiResult.Ok -> rawJson = r.value
                is ApiResult.Err -> error = r.message
            }
            "projects" -> when (val r = repository.listProjects()) {
                is ApiResult.Ok -> projects = r.value
                is ApiResult.Err -> error = r.message
            }
            "knowledge" -> when (val r = repository.listKbArticles()) {
                is ApiResult.Ok -> articles = r.value
                is ApiResult.Err -> error = r.message
            }
            "release_notes" -> when (val r = repository.listReleaseNotes()) {
                is ApiResult.Ok -> notes = r.value
                is ApiResult.Err -> error = r.message
            }
            "discord" -> when (val r = repository.getRawJson { it.getPanel() }) {
                is ApiResult.Ok -> rawJson = r.value
                is ApiResult.Err -> error = r.message
            }
            "history" -> when (val r = repository.getSettingsHistory()) {
                is ApiResult.Ok -> history = r.value
                is ApiResult.Err -> error = r.message
            }
        }
        loading = false
    }

    LaunchedEffect(tab) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text(title) },
            )
        },
    ) { padding ->
        when {
            loading -> SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
            error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(padding).padding(16.dp))
            tab == "projects" -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                if (projects.isEmpty()) item { EmptyOrErrorPane("No projects", "No projects were returned.") }
                else items(projects, key = { it.id.value }) { p ->
                    SettingsListRow(title = p.name, subtitle = listOfNotNull(p.githubRepo, p.releaseSource).joinToString(" · "), icon = Icons.Default.Folder, tone = Tone.INFO)
                }
            }
            tab == "knowledge" -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (caps.canManageSupport) {
                    item {
                        PrimaryPillButton(
                            text = "Sync knowledge",
                            onClick = {
                                scope.launch {
                                    when (val r = repository.syncKb()) {
                                        is ApiResult.Ok -> { onShowMessage("Knowledge sync triggered."); load() }
                                        is ApiResult.Err -> onShowMessage(r.message)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (articles.isEmpty()) item { EmptyOrErrorPane("No articles", "Knowledge coverage entries appear here.") }
                else items(articles, key = { it.id }) { a ->
                    SettingsListRow(
                        title = a.title,
                        subtitle = listOfNotNull(a.source, if (a.confirmed) "Confirmed" else "Unconfirmed", if (a.excluded) "Excluded" else null).joinToString(" · "),
                        icon = Icons.Default.Book,
                        tone = if (a.excluded) Tone.NOTE else Tone.INFO,
                    )
                }
            }
            tab == "release_notes" -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (notes.isEmpty()) item { EmptyOrErrorPane("No release notes", "Fetched release notes appear here.") }
                else items(notes, key = { it.id }) { n ->
                    FieldDisplayBox("${n.projectName} · ${n.tag}", n.body.take(400))
                }
            }
            tab == "history" -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (history.isEmpty()) item { EmptyOrErrorPane("No changes yet", "Settings audit history appears here.") }
                else items(history, key = { it.id }) { h ->
                    FieldDisplayBox(
                        label = "${h.key} · ${h.actorName}",
                        value = "${h.beforeValue ?: "—"} → ${h.afterValue ?: "—"}${h.reason?.let { "\nReason: $it" }.orEmpty()}",
                    )
                }
            }
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InfoBanner(
                    text = when (tab) {
                        "agent" -> "Effective mode follows the stricter of category and project policies. Enabling Send mode or Emergency stop requires admin confirmation."
                        "limits" -> "API key material is always masked and never returned in previews or audit history."
                        "rollout" -> "Review canary status, persona comparisons, legal checks, and regression gates before promotion."
                        "discord" -> "Posting the server panel publicly affects the configured Discord channel."
                        else -> "Live configuration snapshot."
                    },
                    tone = Tone.INFO,
                )
                FieldDisplayBox("Server state ($title)", rawJson?.take(2400).orEmpty().ifBlank { "No payload returned." })
                if (tab == "agent" && caps.isAdmin) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(500) },
                        label = { Text("Audit reason (optional, max 500 chars)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryPillButton(
                        text = "Emergency stop (Off)",
                        destructive = true,
                        onClick = {
                            scope.launch {
                                when (val r = repository.putAgentSettings(mapOf("global_mode" to "off"), reason.trim().ifBlank { "Emergency stop from Android" })) {
                                    is ApiResult.Ok -> { onShowMessage("Agent switched to Off."); load() }
                                    is ApiResult.Err -> onShowMessage(r.message)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
