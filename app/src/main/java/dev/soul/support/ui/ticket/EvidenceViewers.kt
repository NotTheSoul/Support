package dev.soul.support.ui.ticket

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import dev.soul.support.core.model.AttachmentId
import dev.soul.support.core.network.ApiResult
import dev.soul.support.data.support.SupportRepository
import dev.soul.support.ui.components.ErrorInlineCard
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.SkeletonTicketList
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.EvidenceTextStyle
import dev.soul.support.ui.theme.SupportTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogViewerScreen(
    attachmentId: AttachmentId,
    fileName: String,
    repository: SupportRepository,
    wrapLines: Boolean,
    onToggleWrapLines: (Boolean) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var lines by remember(attachmentId) { mutableStateOf<List<String>>(emptyList()) }
    var truncated by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var errorsOnly by remember { mutableStateOf(false) }
    var matchCursor by remember { mutableIntStateOf(0) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { w ->
                        lines.forEach { w.appendLine(it) }
                    }
                    withContext(Dispatchers.Main) { onShowMessage("Saved log copy.") }
                }.onFailure {
                    withContext(Dispatchers.Main) { onShowMessage("Failed to save log.") }
                }
            }
        }
    }

    LaunchedEffect(attachmentId) {
        loading = true
        when (val r = repository.fetchAttachmentText(attachmentId, maxLines = 50_000)) {
            is ApiResult.Ok -> {
                lines = r.value.first
                truncated = r.value.second
            }
            is ApiResult.Err -> error = r.message
        }
        loading = false
    }

    val errorRegex = remember { Regex("""\b(ERROR|FATAL|Exception|Caused by:|SEVERE)\b""", RegexOption.IGNORE_CASE) }
    val matchIndices = remember(lines, query) {
        if (query.isBlank()) emptyList()
        else lines.mapIndexedNotNull { idx, l -> if (l.contains(query, ignoreCase = true)) idx else null }
    }
    val displayed = remember(lines, errorsOnly) {
        if (!errorsOnly) lines.mapIndexed { idx, s -> idx to s }
        else lines.mapIndexedNotNull { idx, s -> if (errorRegex.containsMatchIn(s)) idx to s else null }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text(fileName, maxLines = 1) },
                actions = {
                    IconButton(onClick = { onToggleWrapLines(!wrapLines) }) {
                        Icon(
                            Icons.Default.WrapText,
                            contentDescription = if (wrapLines) "Disable word wrap" else "Enable word wrap",
                            tint = if (wrapLines) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    if (lines.isNotEmpty()) {
                        IconButton(onClick = { saveLauncher.launch(fileName) }) {
                            Icon(Icons.Default.Download, contentDescription = "Save copy")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (truncated) {
                InfoBanner("Showing the first 50,000 lines. Save a copy for full review.", Tone.NOTE, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; matchCursor = 0 },
                    placeholder = { Text("Search log") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                if (matchIndices.isNotEmpty()) {
                    IconButton(onClick = {
                        matchCursor = (matchCursor - 1 + matchIndices.size) % matchIndices.size
                        scope.launch { listState.scrollToItem(matchIndices[matchCursor].coerceAtMost(displayed.lastIndex.coerceAtLeast(0))) }
                    }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match") }
                    IconButton(onClick = {
                        matchCursor = (matchCursor + 1) % matchIndices.size
                        scope.launch { listState.scrollToItem(matchIndices[matchCursor].coerceAtMost(displayed.lastIndex.coerceAtLeast(0))) }
                    }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match") }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = errorsOnly,
                    onClick = { errorsOnly = !errorsOnly },
                    label = { Text("Errors") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                FilterChip(
                    selected = wrapLines,
                    onClick = { onToggleWrapLines(!wrapLines) },
                    label = { Text("Wrap") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                if (matchIndices.isNotEmpty()) {
                    Text("${matchCursor + 1} of ${matchIndices.size}", style = MaterialTheme.typography.labelLarge, color = SupportTheme.colors.mutedInk)
                } else {
                    Text("${lines.size} lines · Server redactions preserved", style = MaterialTheme.typography.labelSmall, color = SupportTheme.colors.mutedInk)
                }
            }

            when {
                loading -> SkeletonTicketList(count = 8)
                error != null -> ErrorInlineCard(error!!, modifier = Modifier.padding(16.dp))
                else -> {
                    val hScroll = rememberScrollState()
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(SupportTheme.colors.surfaceAlt)
                                .then(if (!wrapLines) Modifier.horizontalScroll(hScroll) else Modifier),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            itemsIndexed(displayed, key = { _, pair -> pair.first }) { _, (origIdx, text) ->
                                val isError = errorRegex.containsMatchIn(text)
                                val isMatch = query.isNotBlank() && text.contains(query, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isMatch) SupportTheme.colors.noteSurface else Color.Transparent)
                                        .padding(vertical = 1.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = (origIdx + 1).toString().padStart(5, ' '),
                                        style = EvidenceTextStyle,
                                        color = SupportTheme.colors.mutedInk,
                                    )
                                    Text(
                                        text = text,
                                        style = EvidenceTextStyle.copy(fontWeight = if (isError) FontWeight.SemiBold else FontWeight.Normal),
                                        color = if (isError) SupportTheme.colors.dangerInk else MaterialTheme.colorScheme.onBackground,
                                        softWrap = wrapLines,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(
    attachmentUrl: String,
    fileName: String,
    imageLoader: ImageLoader,
    onBack: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text(fileName, maxLines = 1) },
                actions = {
                    IconButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset zoom")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(SupportTheme.colors.surfaceAlt)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = attachmentUrl,
                imageLoader = imageLoader,
                contentDescription = fileName,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
        }
    }
}
