package dev.soul.support.ui.ticket

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.core.model.ComposerAudience
import dev.soul.support.core.model.MacroInfo
import dev.soul.support.core.model.StagedDraft
import dev.soul.support.core.model.StagedImage
import dev.soul.support.core.model.TicketDetail
import dev.soul.support.core.model.TicketOwnership
import dev.soul.support.ui.components.SettingsListRow
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.theme.ExpressiveDimens
import dev.soul.support.ui.theme.SupportTheme
import java.util.UUID

private val SLASH_MACRO_REGEX = Regex("""(?:^|\s)(/([^\s/]*))$""")

/**
 * Finds an active Discord/Minecraft-style slash macro command at the end of [text],
 * returning the replacement range (covering `/query`) and the query string without `/`.
 * Returns null inside URLs (no whitespace before `/`) or after spaces.
 */
fun findSlashMacroTrigger(text: String): Pair<IntRange, String>? {
    val match = SLASH_MACRO_REGEX.find(text) ?: return null
    val tokenGroup = match.groups[1] ?: return null
    val queryGroup = match.groups[2] ?: return null
    return tokenGroup.range to queryGroup.value
}

fun filterMacrosForSlash(macros: List<MacroInfo>, query: String): List<MacroInfo> {
    if (query.isBlank()) return macros.take(12)
    val q = query.trim().lowercase()
    return macros.filter { m ->
        m.name.lowercase().contains(q) ||
            m.description?.lowercase()?.contains(q) == true ||
            m.tags.any { it.lowercase().contains(q) } ||
            m.body.lowercase().contains(q)
    }.sortedBy { m ->
        val nameLower = m.name.lowercase()
        when {
            nameLower.startsWith(q) -> 0
            nameLower.contains(q) -> 1
            m.tags.any { it.lowercase().startsWith(q) } -> 2
            else -> 3
        }
    }.take(12)
}

private const val MAX_CODE_POINTS = 4_000
private const val MAX_IMAGES = 4
private const val MAX_IMAGE_BYTES = 8L * 1024L * 1024L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TicketComposer(
    detail: TicketDetail,
    audience: ComposerAudience,
    draft: StagedDraft,
    sending: Boolean,
    macros: List<MacroInfo> = emptyList(),
    typingIndicatorText: String? = null,
    typingIndicatorIsAgent: Boolean = false,
    onSelectAudience: (ComposerAudience) -> Unit,
    onTextChange: (String) -> Unit,
    onInsertMacro: (MacroInfo, IntRange) -> Unit = { _, _ -> },
    onStageImage: (StagedImage, ByteArray) -> Unit,
    onRemoveImage: (String) -> Unit,
    onOpenMacros: () -> Unit,
    onOpenRequestFiles: () -> Unit,
    onOpenSendOptions: () -> Unit,
    onSend: () -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val allowedAudiences = remember(detail.access) {
        buildList {
            if (detail.access.manage || detail.access.maintainer) add(ComposerAudience.REPLY)
            if (detail.access.canNote) add(ComposerAudience.NOTE)
            if (detail.access.manage) add(ComposerAudience.WHISPER)
        }
    }
    if (allowedAudiences.isEmpty()) return

    var showAudienceMenu by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES),
    ) { uris: List<Uri> ->
        val remaining = (MAX_IMAGES - draft.stagedImages.size).coerceAtLeast(0)
        uris.take(remaining).forEach { uri ->
            runCatching {
                val cr = context.contentResolver
                val mime = cr.getType(uri) ?: "image/png"
                var fileName = "image.png"
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) fileName = c.getString(0) ?: fileName
                }
                val bytes = cr.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read image.")
                if (bytes.size.toLong() > MAX_IMAGE_BYTES) {
                    onError("$fileName exceeds the 8 MiB limit.")
                } else {
                    onStageImage(
                        StagedImage(
                            localId = UUID.randomUUID().toString(),
                            fileName = fileName,
                            sizeBytes = bytes.size.toLong(),
                            contentType = mime,
                            uploading = true,
                        ),
                        bytes,
                    )
                }
            }.onFailure {
                onError(it.message ?: "Failed to attach image.")
            }
        }
    }

    val codePoints = remember(draft.text) { draft.text.codePointCount(0, draft.text.length) }
    val hasPendingUpload = draft.stagedImages.any { it.uploading || it.error != null }
    val canSend = !sending &&
        !hasPendingUpload &&
        codePoints <= MAX_CODE_POINTS &&
        (draft.text.isNotBlank() || draft.stagedImages.any { it.uploadedId != null })

    val sem = SupportTheme.colors
    val accentColor = when (audience) {
        ComposerAudience.NOTE -> sem.noteInk
        ComposerAudience.WHISPER -> sem.frostInk
        ComposerAudience.REPLY -> MaterialTheme.colorScheme.primary
    }
    val pillBg = when (audience) {
        ComposerAudience.NOTE -> sem.noteSurface
        ComposerAudience.WHISPER -> sem.frostSurface
        ComposerAudience.REPLY -> sem.selectedSurface
    }
    val audienceIcon = when (audience) {
        ComposerAudience.REPLY -> Icons.AutoMirrored.Filled.Reply
        ComposerAudience.NOTE -> Icons.Default.Lock
        ComposerAudience.WHISPER -> Icons.Default.SmartToy
    }

    val playerLabel = detail.contact?.displayName ?: "player"
    val audienceHint = when (audience) {
        ComposerAudience.REPLY -> if (detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage) {
            "Visible to $playerLabel · claims"
        } else {
            "Visible to $playerLabel"
        }
        ComposerAudience.NOTE -> "Staff only"
        ComposerAudience.WHISPER -> "${detail.personaName} + staff"
    }

    val slashTrigger = remember(draft.text, audience, detail.access.manage) {
        if (audience == ComposerAudience.REPLY && detail.access.manage) findSlashMacroTrigger(draft.text) else null
    }
    val slashSuggestions = remember(slashTrigger, macros) {
        if (slashTrigger != null) filterMacrosForSlash(macros, slashTrigger.second) else emptyList()
    }

    val showManageTools = audience == ComposerAudience.REPLY && detail.access.manage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Discord/Minecraft-style slash macro autocomplete popup above composer
        if (slashTrigger != null && macros.isNotEmpty()) {
            Surface(
                color = sem.surfaceAlt,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .testTag("slash_macro_popup"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = null,
                            tint = sem.frostInk,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (slashTrigger.second.isBlank()) "Macros" else "Macros matching /${slashTrigger.second}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${slashSuggestions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.mutedInk,
                        )
                    }
                    HorizontalDivider(color = sem.divider)
                    if (slashSuggestions.isEmpty()) {
                        Text(
                            text = "No macros match /${slashTrigger.second}",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.mutedInk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 216.dp),
                        ) {
                            items(slashSuggestions, key = { it.id.value }) { macro ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button) {
                                            onInsertMacro(macro, slashTrigger.first)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(sem.frostSurface),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Default.Bolt,
                                            contentDescription = null,
                                            tint = sem.frostInk,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = "/${macro.name}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = macro.description?.takeIf { it.isNotBlank() } ?: macro.body.replace('\n', ' '),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = sem.mutedInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (macro.resolution != null) {
                                        StatusBadge("Resolves", Tone.SUCCESS, compact = true)
                                    } else if (macro.requestKinds.isNotEmpty()) {
                                        StatusBadge("+${macro.requestKinds.size} file", Tone.INFO, compact = true)
                                    }
                                }
                                HorizontalDivider(color = sem.divider.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        // Live typing/working status strip (only when real backend signal is active)
        if (!typingIndicatorText.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (typingIndicatorIsAgent) sem.frostSurface.copy(alpha = 0.65f)
                        else sem.selectedSurface.copy(alpha = 0.65f),
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag("ticket_typing_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(11.dp),
                    strokeWidth = 1.6.dp,
                    color = if (typingIndicatorIsAgent) sem.frostInk else MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = typingIndicatorText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = if (typingIndicatorIsAgent) sem.frostInk else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Compact bottom dock composer matching Medium-Reply reference design
        Surface(
            color = sem.surfaceAlt,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Row 1: Audience dropdown pill · Visible to <player> · More options (...)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .clickable(enabled = allowedAudiences.size > 1, role = Role.DropdownList) {
                                    showAudienceMenu = true
                                }
                                .padding(
                                    start = 11.dp,
                                    end = if (allowedAudiences.size > 1) 7.dp else 12.dp,
                                    top = 6.dp,
                                    bottom = 6.dp,
                                )
                                .testTag("composer_audience_picker"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = audienceIcon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = audience.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = accentColor,
                                maxLines = 1,
                            )
                            if (allowedAudiences.size > 1) {
                                Icon(
                                    imageVector = Icons.Default.ExpandMore,
                                    contentDescription = "Switch reply mode",
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showAudienceMenu,
                            onDismissRequest = { showAudienceMenu = false },
                            containerColor = sem.surfaceAlt,
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            allowedAudiences.forEachIndexed { idx, mode ->
                                val modeIcon = when (mode) {
                                    ComposerAudience.REPLY -> Icons.AutoMirrored.Filled.Reply
                                    ComposerAudience.NOTE -> Icons.Default.Lock
                                    ComposerAudience.WHISPER -> Icons.Default.SmartToy
                                }
                                val modeTint = when (mode) {
                                    ComposerAudience.REPLY -> MaterialTheme.colorScheme.primary
                                    ComposerAudience.NOTE -> sem.noteInk
                                    ComposerAudience.WHISPER -> sem.frostInk
                                }
                                val modeSub = when (mode) {
                                    ComposerAudience.REPLY -> "Visible to $playerLabel"
                                    ComposerAudience.NOTE -> "Staff only"
                                    ComposerAudience.WHISPER -> "Guide ${detail.personaName}"
                                }
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(modeIcon, contentDescription = null, tint = modeTint, modifier = Modifier.size(18.dp))
                                    },
                                    text = {
                                        Column {
                                            Text(
                                                mode.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (mode == audience) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (mode == audience) modeTint else MaterialTheme.colorScheme.onBackground,
                                            )
                                            Text(
                                                modeSub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sem.mutedInk,
                                            )
                                        }
                                    },
                                    onClick = {
                                        showAudienceMenu = false
                                        onSelectAudience(mode)
                                    },
                                    modifier = Modifier.testTag("composer_tab_idx_$idx"),
                                )
                            }
                        }
                    }

                    Text(
                        text = if (codePoints > 0) "$audienceHint · $codePoints" else audienceHint,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = when {
                            codePoints > MAX_CODE_POINTS -> sem.dangerInk
                            audience == ComposerAudience.NOTE -> sem.noteInk
                            audience == ComposerAudience.WHISPER -> sem.frostInk
                            else -> sem.mutedInk
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    if (showManageTools) {
                        IconButton(
                            onClick = onOpenSendOptions,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("composer_send_options_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "More send options",
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Staged images strip (only shown when images attached)
                if (draft.stagedImages.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        draft.stagedImages.forEach { img ->
                            StatusBadge(
                                text = when {
                                    img.uploading -> "${img.fileName} · uploading"
                                    img.error != null -> "${img.fileName} · failed"
                                    else -> img.fileName
                                },
                                tone = when {
                                    img.error != null -> Tone.DANGER
                                    img.uploading -> Tone.NOTE
                                    else -> Tone.INFO
                                },
                                compact = true,
                                modifier = Modifier.clickable { onRemoveImage(img.localId) },
                            )
                        }
                    }
                }

                // Row 2: [+] circle · [ Message…        ⚡ ] pill · [ ➤ ] rounded-square send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showManageTools) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
                                    .clickable(role = Role.Button) { showAttachMenu = true }
                                    .testTag("composer_attach_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Attach or request files",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = showAttachMenu,
                                onDismissRequest = { showAttachMenu = false },
                                containerColor = sem.surfaceAlt,
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    text = { Text("Attach image", fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        showAttachMenu = false
                                        if (draft.stagedImages.size >= MAX_IMAGES) {
                                            onError("Maximum $MAX_IMAGES images per message.")
                                        } else {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Default.NoteAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    text = { Text("Request files", fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        showAttachMenu = false
                                        onOpenRequestFiles()
                                    },
                                    modifier = Modifier.testTag("composer_request_files_button"),
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = sem.frostInk)
                                    },
                                    text = { Text("Insert macro", fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        showAttachMenu = false
                                        onOpenMacros()
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp, max = 120.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.78f))
                            .padding(
                                start = 16.dp,
                                end = if (showManageTools) 4.dp else 14.dp,
                                top = 4.dp,
                                bottom = 4.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (draft.text.isEmpty()) {
                                Text(
                                    text = when (audience) {
                                        ComposerAudience.REPLY -> "Message…"
                                        ComposerAudience.NOTE -> "Add internal note…"
                                        ComposerAudience.WHISPER -> "Guide ${detail.personaName}…"
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = sem.mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = draft.text,
                                onValueChange = onTextChange,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    lineHeight = 20.sp,
                                ),
                                cursorBrush = SolidColor(accentColor),
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("composer_text_input"),
                            )
                        }

                        if (showManageTools) {
                            IconButton(
                                onClick = onOpenMacros,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("composer_macro_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "Macros",
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    val sendBg = if (canSend) accentColor else sem.selectedSurface
                    val sendFg = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(sendBg)
                            .clickable(enabled = canSend, role = Role.Button, onClick = onSend)
                            .testTag("composer_send_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sending) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = sendFg)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = if (audience == ComposerAudience.REPLY && detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage) "Claim and send" else audience.buttonLabel,
                                tint = sendFg,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendOptionsSheet(
    canResolve: Boolean,
    canTriage: Boolean,
    onSendPlain: () -> Unit,
    onSendAndResolve: () -> Unit,
    onSendAsTriage: () -> Unit,
    onAskIfFixed: () -> Unit,
    onInsertMacro: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = SupportTheme.colors.surfaceAlt,
    ) {
        val total = 3 + (if (canResolve) 1 else 0) + (if (canTriage) 1 else 0)
        var idx = 0
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(ExpressiveDimens.GroupGap),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Send options", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            SettingsListRow(
                title = "Send reply",
                subtitle = "Visible to the player",
                icon = Icons.AutoMirrored.Filled.Send,
                tone = Tone.INFO,
                groupIndex = idx++,
                groupCount = total,
                onClick = { onDismiss(); onSendPlain() },
            )
            if (canResolve) {
                SettingsListRow(
                    title = "Send and resolve",
                    subtitle = "Choose an outcome before sending",
                    icon = Icons.Default.Lock,
                    tone = Tone.SUCCESS,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onSendAndResolve() },
                )
            }
            if (canTriage) {
                SettingsListRow(
                    title = "Send as triage",
                    subtitle = "Do not take a new claim",
                    icon = Icons.AutoMirrored.Filled.Reply,
                    tone = Tone.NEUTRAL,
                    groupIndex = idx++,
                    groupCount = total,
                    onClick = { onDismiss(); onSendAsTriage() },
                )
            }
            SettingsListRow(
                title = "Ask if fixed",
                subtitle = "Includes the server fix prompt",
                icon = Icons.Default.NoteAdd,
                tone = Tone.INFO,
                groupIndex = idx++,
                groupCount = total,
                onClick = { onDismiss(); onAskIfFixed() },
            )
            SettingsListRow(
                title = "Insert a macro",
                subtitle = "Preview rendered text and side effects",
                icon = Icons.Default.Bolt,
                tone = Tone.FROST,
                groupIndex = idx,
                groupCount = total,
                onClick = { onDismiss(); onInsertMacro() },
            )
        }
    }
}
