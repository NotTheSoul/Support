package dev.soul.support.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.MacroInfo
import dev.soul.support.core.model.MacroTemplate
import dev.soul.support.core.model.RuleInfo
import dev.soul.support.core.model.RuleTestResult
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TemplateLauncher
import dev.soul.support.core.model.TemplateOs
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.FieldDisplayBox
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacrosScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var macros by remember { mutableStateOf<List<MacroInfo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<MacroInfo?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    suspend fun load() {
        loading = true
        error = null
        when (val r = repository.listMacros()) {
            is ApiResult.Ok -> macros = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    val filtered = remember(macros, query) {
        if (query.isBlank()) macros else macros.filter { it.name.contains(query, true) || it.body.contains(query, true) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Macros") },
                actions = {
                    if (caps.canManageRules) {
                        IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, contentDescription = "Create macro") }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Search macros") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            when {
                loading -> SkeletonTicketList(count = 5)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                filtered.isEmpty() -> EmptyOrErrorPane("No macros", "Create a macro template to speed up replies.", icon = Icons.Default.Bolt, tone = Tone.FROST)
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    items(filtered, key = { it.id.value }) { m ->
                        SettingsListRow(
                            title = m.name,
                            subtitle = buildString { if (m.triage) append("Triage · "); append(m.body.take(80)) },
                            icon = Icons.Default.Bolt,
                            tone = if (m.triage) Tone.SUCCESS else Tone.FROST,
                            onClick = { editing = m },
                        )
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        val current = editing
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var body by remember(current) { mutableStateOf(current?.body.orEmpty()) }
        var triage by remember(current) { mutableStateOf(current?.triage ?: false) }
        val validationError = remember(body) { MacroTemplate.validate(body).firstOrNull() }
        val preview = remember(body) {
            MacroTemplate.renderPreview(
                body = body,
                os = TemplateOs.WINDOWS,
                launcher = TemplateLauncher.ONECLIENT,
            )
        }

        ModalBottomSheet(onDismissRequest = { showCreate = false; editing = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (current == null) "New macro" else "Edit macro", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Template body") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                if (validationError != null) InfoBanner(validationError, Tone.DANGER)
                FieldDisplayBox("Preview (Windows · OneClient)", preview.ifBlank { "…" })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = triage, onCheckedChange = { triage = it })
                    Text("Triage macro (does not claim ticket)")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (current != null && caps.canManageRules) {
                        SecondaryPillButton(text = "Delete", onClick = {
                            scope.launch {
                                repository.deleteMacro(current.id)
                                showCreate = false; editing = null; load()
                            }
                        }, modifier = Modifier.weight(1f))
                    }
                    if (caps.canManageRules) {
                        PrimaryPillButton(
                            text = "Save macro",
                            enabled = name.isNotBlank() && body.isNotBlank() && validationError == null,
                            onClick = {
                                scope.launch {
                                    val payload = mapOf("name" to name.trim(), "body" to body, "triage" to triage)
                                    when (val r = repository.saveMacro(current?.id, payload)) {
                                        is ApiResult.Ok -> { onShowMessage("Macro saved."); showCreate = false; editing = null; load() }
                                        is ApiResult.Err -> onShowMessage(r.message)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rules by remember { mutableStateOf<List<RuleInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<RuleInfo?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    suspend fun load() {
        loading = true
        error = null
        when (val r = repository.listRules()) {
            is ApiResult.Ok -> rules = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }
    LaunchedEffect(Unit) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Rules") },
                actions = {
                    if (caps.canManageRules) {
                        IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, contentDescription = "Create rule") }
                    }
                },
            )
        },
    ) { padding ->
        when {
            loading -> SkeletonTicketList(count = 5, modifier = Modifier.padding(padding))
            error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(padding).padding(16.dp))
            rules.isEmpty() -> EmptyOrErrorPane("No rules", "Create a suggestion or auto-reply rule.", icon = Icons.Default.Rule, tone = Tone.FROST, modifier = Modifier.padding(padding))
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                items(rules, key = { it.id.value }) { rule ->
                    SettingsListRow(
                        title = rule.name,
                        subtitle = "${if (rule.autoReply) "Auto reply" else "Suggest"} · ${if (rule.enabled) "Enabled" else "Paused"}${rule.macroName?.let { " · $it" }.orEmpty()}",
                        icon = Icons.Default.Rule,
                        tone = if (rule.autoReply) Tone.NOTE else Tone.FROST,
                        onClick = { editing = rule },
                    )
                }
            }
        }
    }

    if (showCreate || editing != null) {
        val current = editing
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var keywords by remember(current) { mutableStateOf(current?.keywords?.joinToString(", ").orEmpty()) }
        var signatures by remember(current) { mutableStateOf(current?.logSignatures?.joinToString("\n").orEmpty()) }
        var autoReply by remember(current) { mutableStateOf(current?.autoReply ?: false) }
        var firstOnly by remember(current) { mutableStateOf(current?.firstMessageOnly ?: true) }
        var testResult by remember { mutableStateOf<RuleTestResult?>(null) }

        ModalBottomSheet(onDismissRequest = { showCreate = false; editing = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(if (current == null) "New rule" else "Edit rule", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Keywords (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = signatures, onValueChange = { signatures = it }, label = { Text("Log signatures (one per line)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = firstOnly, onCheckedChange = { firstOnly = it })
                    Text("First message only")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autoReply, onCheckedChange = { autoReply = it }, enabled = caps.isAdmin || !autoReply)
                    Text("Auto reply (requires admin policy)")
                }
                testResult?.let { tr ->
                    InfoBanner("${tr.checked} checked · ${tr.matched} matched · No messages sent.", Tone.SUCCESS)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryPillButton(
                        text = "Test rule",
                        onClick = {
                            scope.launch {
                                val payload = mapOf(
                                    "name" to name.trim(),
                                    "keywords" to keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                    "log_signatures" to signatures.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                    "first_message_only" to firstOnly,
                                    "days" to 7,
                                )
                                when (val r = repository.testRule(payload, 7)) {
                                    is ApiResult.Ok -> testResult = r.value
                                    is ApiResult.Err -> onShowMessage(r.message)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (caps.canManageRules) {
                        PrimaryPillButton(
                            text = "Save rule",
                            enabled = name.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    val payload = mapOf(
                                        "name" to name.trim(),
                                        "keywords" to keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                        "log_signatures" to signatures.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                        "auto_reply" to autoReply,
                                        "first_message_only" to firstOnly,
                                    )
                                    when (val r = repository.saveRule(current?.id, payload)) {
                                        is ApiResult.Ok -> { onShowMessage("Rule saved."); showCreate = false; editing = null; load() }
                                        is ApiResult.Err -> onShowMessage(r.message)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1.2f),
                        )
                    }
                }
            }
        }
    }
}
