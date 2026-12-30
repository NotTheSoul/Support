package dev.soul.support.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@Composable
private fun expressiveInputColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.background,
    unfocusedContainerColor = MaterialTheme.colorScheme.background,
    disabledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = SupportTheme.colors.mutedInk,
)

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
    var triageOnly by remember { mutableStateOf(false) }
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

    val filtered = remember(macros, query, triageOnly) {
        macros.filter { m ->
            val matchesQuery = query.isBlank() || m.name.contains(query, true) || m.body.contains(query, true)
            val matchesTriage = !triageOnly || m.triage
            matchesQuery && matchesTriage
        }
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
                        "Macros",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                actions = {
                    if (caps.canManageRules) {
                        IconButton(onClick = { showCreate = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Create macro")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding)
                    .padding(top = 4.dp, bottom = 8.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SupportTheme.colors.surfaceAlt)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = SupportTheme.colors.mutedInk,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = if (triageOnly) "Search triage macros" else "Search macros",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SupportTheme.colors.mutedInk,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = SupportTheme.colors.mutedInk)
                    }
                }
                IconButton(onClick = { triageOnly = !triageOnly }) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = if (triageOnly) "Show all macros" else "Filter triage macros",
                        tint = if (triageOnly) MaterialTheme.colorScheme.primary else SupportTheme.colors.mutedInk,
                    )
                }
            }
            when {
                loading -> SkeletonTicketList(count = 6)
                error != null -> ErrorInlineCard(
                    error!!,
                    onRetry = { scope.launch { load() } },
                    modifier = Modifier.padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 12.dp),
                )
                filtered.isEmpty() -> EmptyOrErrorPane(
                    title = if (triageOnly) "No triage macros" else "No macros",
                    subtitle = if (triageOnly) "Turn off the triage filter to view all macros." else "Create a macro template to speed up replies.",
                    icon = Icons.Default.Bolt,
                    tone = Tone.FROST,
                    primaryLabel = if (triageOnly) "Show all" else null,
                    onPrimary = if (triageOnly) { { triageOnly = false } } else null,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                        vertical = 8.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
                ) {
                    itemsIndexed(filtered, key = { _, m -> m.id.value }) { idx, m ->
                        val previewLine = remember(m.body) { m.body.replace('\n', ' ').trim().take(80) }
                        SettingsListRow(
                            title = m.name,
                            subtitle = if (m.triage) "Triage · $previewLine" else previewLine,
                            icon = Icons.Default.Bolt,
                            tone = if (m.triage) Tone.SUCCESS else Tone.INFO,
                            groupIndex = idx,
                            groupCount = filtered.size,
                            onClick = { editing = m },
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        val current = editing
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
        val inputColors = expressiveInputColors()

        ModalBottomSheet(
            onDismissRequest = { showCreate = false; editing = null },
            sheetState = sheetState,
            containerColor = SupportTheme.colors.surfaceAlt,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (current == null) "New macro" else "Edit macro",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showCreate = false; editing = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Template body") },
                    minLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (validationError != null) InfoBanner(validationError, Tone.DANGER)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Preview (Windows · OneClient)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SupportTheme.colors.mutedInk,
                        )
                        Text(
                            preview.ifBlank { "…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .clickable(role = Role.Checkbox) { triage = !triage }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = triage, onCheckedChange = { triage = it })
                    Text(
                        "Triage macro (does not claim ticket)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (current != null && caps.canManageRules) {
                        SecondaryPillButton(
                            text = "Delete",
                            onClick = {
                                scope.launch {
                                    repository.deleteMacro(current.id)
                                    showCreate = false; editing = null; load()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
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
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        "Rules",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                actions = {
                    if (caps.canManageRules) {
                        IconButton(onClick = { showCreate = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Create rule")
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            loading -> SkeletonTicketList(count = 6, modifier = Modifier.padding(padding))
            error != null -> ErrorInlineCard(
                error!!,
                onRetry = { scope.launch { load() } },
                modifier = Modifier.padding(padding).padding(horizontal = ExpressiveDimens.ScreenHorizontalPadding, vertical = 12.dp),
            )
            rules.isEmpty() -> EmptyOrErrorPane(
                "No rules",
                "Create a suggestion or auto-reply rule.",
                icon = Icons.Default.Rule,
                tone = Tone.INFO,
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    horizontal = ExpressiveDimens.ScreenHorizontalPadding,
                    vertical = 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
            ) {
                itemsIndexed(rules, key = { _, rule -> rule.id.value }) { idx, rule ->
                    SettingsListRow(
                        title = rule.name,
                        subtitle = "${if (rule.autoReply) "Auto reply" else "Suggest"} · ${if (rule.enabled) "Enabled" else "Paused"}${rule.macroName?.let { " · $it" }.orEmpty()}",
                        icon = Icons.Default.Rule,
                        tone = if (rule.autoReply) Tone.NOTE else Tone.INFO,
                        groupIndex = idx,
                        groupCount = rules.size,
                        onClick = { editing = rule },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showCreate || editing != null) {
        val current = editing
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var keywords by remember(current) { mutableStateOf(current?.keywords?.joinToString(", ").orEmpty()) }
        var signatures by remember(current) { mutableStateOf(current?.logSignatures?.joinToString("\n").orEmpty()) }
        var autoReply by remember(current) { mutableStateOf(current?.autoReply ?: false) }
        var firstOnly by remember(current) { mutableStateOf(current?.firstMessageOnly ?: true) }
        var testResult by remember { mutableStateOf<RuleTestResult?>(null) }
        val inputColors = expressiveInputColors()

        ModalBottomSheet(
            onDismissRequest = { showCreate = false; editing = null },
            sheetState = sheetState,
            containerColor = SupportTheme.colors.surfaceAlt,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (current == null) "New rule" else "Edit rule",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showCreate = false; editing = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Keywords (comma-separated)") },
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = signatures,
                    onValueChange = { signatures = it },
                    label = { Text("Log signatures (one per line)") },
                    minLines = 2,
                    shape = RoundedCornerShape(16.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clickable(role = Role.Checkbox) { firstOnly = !firstOnly }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = firstOnly, onCheckedChange = { firstOnly = it })
                        Text("First message only", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    }
                    val canToggleAuto = caps.isAdmin || !autoReply
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clickable(enabled = canToggleAuto, role = Role.Checkbox) { autoReply = !autoReply }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = autoReply, onCheckedChange = { autoReply = it }, enabled = canToggleAuto)
                        Text("Auto reply (requires admin policy)", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    }
                }
                testResult?.let { tr ->
                    InfoBanner("${tr.checked} checked · ${tr.matched} matched · No messages sent.", Tone.SUCCESS)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
