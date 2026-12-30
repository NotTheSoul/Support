package dev.soul.support.ui.operations

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.soul.support.core.model.ProjectId
import dev.soul.support.core.model.ReleaseWatchInfo
import dev.soul.support.core.model.SupportCapabilities
import dev.soul.support.core.model.TestBuildInfo
import dev.soul.support.core.model.TicketId
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.EmptyOrErrorPane
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestBuildsScreen(
    repository: SupportRepository,
    caps: SupportCapabilities,
    onBack: () -> Unit,
    onUploadBuild: (String) -> Unit,
    onOpenWatches: (TicketId) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("outstanding") }
    var builds by remember { mutableStateOf<List<TestBuildInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var badTarget by remember { mutableStateOf<TestBuildInfo?>(null) }
    var badReason by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        error = null
        when (val r = repository.listTestBuilds(filter)) {
            is ApiResult.Ok -> builds = r.value
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }

    LaunchedEffect(filter) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Test builds", style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) },
                actions = {
                    if (caps.canUploadBuilds) {
                        IconButton(onClick = { onUploadBuild("none") }) { Icon(Icons.Default.Add, contentDescription = "Upload test build") }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            dev.soul.support.ui.theme.ExpressiveConnectedToggle(
                items = listOf("outstanding", "bad", "expired", "all"),
                selectedItem = filter,
                label = {
                    when (it) {
                        "outstanding" -> "Outstanding"
                        "bad" -> "Bad"
                        "expired" -> "Expired"
                        else -> "All"
                    }
                },
                onSelect = { filter = it },
                modifier = Modifier.padding(horizontal = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding, vertical = 8.dp),
            )
            when {
                loading -> SkeletonTicketList(count = 4)
                error != null -> ErrorInlineCard(error!!, onRetry = { scope.launch { load() } }, modifier = Modifier.padding(16.dp))
                builds.isEmpty() -> EmptyOrErrorPane("No test builds", "No builds match this filter. Try another status or select All.", icon = Icons.Default.Build)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding,
                        end = dev.soul.support.ui.theme.ExpressiveDimens.ScreenHorizontalPadding,
                        top = 4.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(builds, key = { it.id.value }) { b ->
                        androidx.compose.material3.Surface(
                            color = SupportTheme.colors.surfaceAlt,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatusBadge(b.state, if (b.badReason != null) Tone.DANGER else Tone.SUCCESS, compact = true)
                                Text(b.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                                Text(listOfNotNull(b.projectName ?: b.projectId.value, b.ticketNumber?.toString(), b.fileName).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = SupportTheme.colors.mutedInk)
                                if (!b.playerOutcome.isNullOrBlank()) InfoBanner("Player feedback: ${b.playerOutcome}", Tone.INFO)
                                if (!b.badReason.isNullOrBlank()) InfoBanner("Marked bad: ${b.badReason}", Tone.DANGER)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (caps.canUploadBuilds && b.badReason == null) {
                                        SecondaryPillButton(text = "Mark bad", onClick = { badTarget = b; badReason = "" }, modifier = Modifier.weight(1f))
                                    }
                                    if (b.ticketId != null) {
                                        PrimaryPillButton(text = "Watch release", onClick = { onOpenWatches(b.ticketId) }, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val target = badTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { badTarget = null },
            title = { Text("Mark build bad?") },
            text = {
                OutlinedTextField(value = badReason, onValueChange = { badReason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(enabled = badReason.isNotBlank(), onClick = {
                    scope.launch {
                        when (val r = repository.markBuildBad(target.id.value, badReason.trim())) {
                            is ApiResult.Ok -> { onShowMessage("Build marked bad."); load() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        badTarget = null
                    }
                }) { Text("Confirm", color = SupportTheme.colors.dangerInk) }
            },
            dismissButton = { TextButton(onClick = { badTarget = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadBuildScreen(
    initialTicketId: String,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ticketIdText by remember { mutableStateOf(if (initialTicketId == "none") "" else initialTicketId) }
    var projectIdText by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var targetVersion by remember { mutableStateOf("") }
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileUri = uri
            var name = "build.jar"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
            fileName = name
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Upload build") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(value = projectIdText, onValueChange = { projectIdText = it }, label = { Text("Project ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = ticketIdText, onValueChange = { ticketIdText = it }, label = { Text("Recipient ticket UUID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Build label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = targetVersion, onValueChange = { targetVersion = it }, label = { Text("Target release (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            SettingsListRow(
                title = if (fileName.isNotBlank()) fileName else "Choose .jar or .zip",
                subtitle = "Max 150 MiB · Streamed SHA-256 checksum",
                icon = Icons.Default.UploadFile,
                tone = Tone.INFO,
                onClick = { picker.launch(arrayOf("application/java-archive", "application/zip", "application/octet-stream")) },
            )
            if (uploading) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
            InfoBanner("Upload uses a short-lived signed storage URL with zero auth headers. Delivery is confirmed separately after storage verification.", Tone.INFO)
            PrimaryPillButton(
                text = if (uploading) "Uploading…" else "Upload build",
                enabled = !uploading && fileUri != null && ticketIdText.isNotBlank() && projectIdText.isNotBlank() && label.isNotBlank(),
                onClick = {
                    val uri = fileUri ?: return@PrimaryPillButton
                    scope.launch {
                        uploading = true
                        progress = 0f
                        when (
                            val r = repository.uploadTestBuild(
                                resolver = context.contentResolver,
                                uri = uri,
                                ticketId = TicketId(ticketIdText.trim()),
                                projectId = ProjectId(projectIdText.trim()),
                                label = label.trim(),
                                fileName = fileName,
                                targetVersion = targetVersion.trim().ifBlank { null },
                                onProgress = { p -> progress = p },
                            )
                        ) {
                            is ApiResult.Ok -> { onShowMessage("Uploaded. Awaiting server verification and delivery."); onBack() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                        uploading = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseWatchesScreen(
    ticketId: TicketId,
    repository: SupportRepository,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var watches by remember { mutableStateOf<List<ReleaseWatchInfo>>(emptyList()) }
    var projectId by remember { mutableStateOf("") }
    var modId by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("The release with your fix is available now.") }

    suspend fun load() {
        val r = repository.getTicket(ticketId, markRead = false)
        if (r is ApiResult.Ok) {
            watches = r.value.releaseWatches
            if (projectId.isBlank()) projectId = r.value.summary.projectIds.firstOrNull()?.value.orEmpty()
        }
    }
    LaunchedEffect(ticketId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Release watches") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoBanner("A release watch can notify the player when a version ships without snoozing this ticket.", Tone.INFO)
            OutlinedTextField(value = projectId, onValueChange = { projectId = it }, label = { Text("Project ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = modId, onValueChange = { modId = it }, label = { Text("Mod ID (optional, for bundles)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text("Target version") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message for player") }, modifier = Modifier.fillMaxWidth())
            PrimaryPillButton(
                text = "Add release watch",
                enabled = projectId.isNotBlank() && version.isNotBlank(),
                onClick = {
                    scope.launch {
                        when (val r = repository.addReleaseWatch(ticketId, ProjectId(projectId.trim()), modId.trim().ifBlank { null }, version.trim(), message.trim().ifBlank { null })) {
                            is ApiResult.Ok -> { onShowMessage("Release watch added."); version = ""; load() }
                            is ApiResult.Err -> onShowMessage(r.message)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            watches.forEach { w ->
                SettingsListRow(
                    title = "${w.projectName ?: w.projectId.value} · ${w.version}",
                    subtitle = w.message ?: if (w.firedAt != null) "Fired" else "Waiting",
                    icon = Icons.Default.RocketLaunch,
                    tone = if (w.firedAt != null) Tone.SUCCESS else Tone.INFO,
                    trailing = {
                        TextButton(onClick = {
                            scope.launch { repository.removeReleaseWatch(ticketId, w.id); load() }
                        }) { Text("Remove") }
                    },
                )
            }
        }
    }
}
