package dev.soul.support.ui.ticket

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import dev.soul.support.ui.components.StatusBadge
import dev.soul.support.ui.components.Tone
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

    val accentColor = when (audience) {
        ComposerAudience.NOTE -> SupportTheme.colors.noteInk
        ComposerAudience.WHISPER -> SupportTheme.colors.frostInk
        ComposerAudience.REPLY -> MaterialTheme.colorScheme.primary
    }

    val playerLabel = detail.contact?.displayName ?: "player"
    val audienceHint = when (audience) {
        ComposerAudience.REPLY -> if (detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage) {
            "$playerLabel sees · claims"
        } else {
            "$playerLabel sees"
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

    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Discord/Minecraft-style slash macro autocomplete popup above composer
            if (slashTrigger != null && macros.isNotEmpty()) {
                Surface(
                    color = SupportTheme.colors.surfaceAlt,
                    shadowElevation = 6.dp,
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .border(1.dp, SupportTheme.colors.divider, RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        .testTag("slash_macro_popup"),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = SupportTheme.colors.frostInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (slashTrigger.second.isBlank()) "Macros" else "Macros matching /${slashTrigger.second}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SupportTheme.colors.mutedInk,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${slashSuggestions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SupportTheme.colors.mutedInk,
                            )
                        }
                        HorizontalDivider(color = SupportTheme.colors.divider)
                        if (slashSuggestions.isEmpty()) {
                            Text(
                                text = "No macros match /${slashTrigger.second}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SupportTheme.colors.mutedInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(SupportTheme.colors.frostSurface),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = SupportTheme.colors.frostInk,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "/${macro.name}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = macro.description?.takeIf { it.isNotBlank() } ?: macro.body.replace('\n', ' '),
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                                color = SupportTheme.colors.mutedInk,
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
                                    HorizontalDivider(color = SupportTheme.colors.divider.copy(alpha = 0.5f))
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
                        .background(
                            if (typingIndicatorIsAgent) SupportTheme.colors.frostSurface.copy(alpha = 0.55f)
                            else SupportTheme.colors.selectedSurface.copy(alpha = 0.55f),
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("ticket_typing_indicator"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.6.dp,
                        color = if (typingIndicatorIsAgent) SupportTheme.colors.frostInk else SupportTheme.colors.selectedInk,
                    )
                    Text(
                        text = typingIndicatorText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = if (typingIndicatorIsAgent) SupportTheme.colors.frostInk else SupportTheme.colors.selectedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = SupportTheme.colors.divider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Compact top row: audience tabs + concise visibility indicator + counter (only when typing)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    allowedAudiences.forEach { aud ->
                        val selected = aud == audience
                        val (bg, fg) = if (selected) {
                            when (aud) {
                                ComposerAudience.REPLY -> SupportTheme.colors.selectedSurface to SupportTheme.colors.selectedInk
                                ComposerAudience.NOTE -> SupportTheme.colors.noteSurface to SupportTheme.colors.noteInk
                                ComposerAudience.WHISPER -> SupportTheme.colors.frostSurface to SupportTheme.colors.frostInk
                            }
                        } else Color.Transparent to SupportTheme.colors.mutedInk

                        val icon = when (aud) {
                            ComposerAudience.REPLY -> Icons.AutoMirrored.Filled.Reply
                            ComposerAudience.NOTE -> Icons.Default.Lock
                            ComposerAudience.WHISPER -> Icons.Default.SmartToy
                        }

                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable(role = Role.Tab) { onSelectAudience(aud) }
                                .testTag("composer_tab_${aud.name.lowercase()}")
                                .padding(horizontal = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = aud.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                ),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (codePoints > 0) "$audienceHint · $codePoints" else audienceHint,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = when {
                            codePoints > MAX_CODE_POINTS -> SupportTheme.colors.dangerInk
                            audience == ComposerAudience.NOTE -> SupportTheme.colors.noteInk
                            audience == ComposerAudience.WHISPER -> SupportTheme.colors.frostInk
                            else -> SupportTheme.colors.mutedInk
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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

                // Compact inline input + send pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp, max = 112.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SupportTheme.colors.surfaceAlt)
                            .border(
                                width = 1.dp,
                                color = if (draft.text.isNotEmpty()) accentColor.copy(alpha = 0.45f) else SupportTheme.colors.divider,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.text.isEmpty()) {
                            Text(
                                text = when (audience) {
                                    ComposerAudience.REPLY -> if (detail.access.manage) "Reply to $playerLabel… (/ for macros)" else "Reply to $playerLabel…"
                                    ComposerAudience.NOTE -> "Add internal note…"
                                    ComposerAudience.WHISPER -> "Guide ${detail.personaName}…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SupportTheme.colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draft.text,
                            onValueChange = onTextChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                lineHeight = 19.sp,
                            ),
                            cursorBrush = SolidColor(accentColor),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("composer_text_input"),
                        )
                    }

                    val sendLabel = when {
                        sending -> "…"
                        audience == ComposerAudience.REPLY && detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage -> "Claim"
                        else -> audience.buttonLabel
                    }
                    Button(
                        onClick = onSend,
                        enabled = canSend,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("composer_send_button"),
                    ) {
                        if (sending) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = sendLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }
                }

                // Ultra-compact tools row shown only for public replies when staff can manage
                if (audience == ComposerAudience.REPLY && detail.access.manage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        CompactComposerTool(
                            icon = Icons.Default.AttachFile,
                            label = "Image",
                            onClick = {
                                if (draft.stagedImages.size >= MAX_IMAGES) {
                                    onError("Maximum $MAX_IMAGES images per message.")
                                } else {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                            testTag = "composer_attach_button",
                        )
                        CompactComposerTool(
                            icon = Icons.Default.Bolt,
                            label = "Macro",
                            onClick = onOpenMacros,
                            testTag = "composer_macro_button",
                        )
                        CompactComposerTool(
                            icon = Icons.Default.NoteAdd,
                            label = "Files",
                            onClick = onOpenRequestFiles,
                            testTag = "composer_request_files_button",
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = onOpenSendOptions)
                                .testTag("composer_send_options_button")
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "Options",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = SupportTheme.colors.mutedInk,
                            )
                            Icon(
                                Icons.Default.ExpandMore,
                                contentDescription = "More send options",
                                tint = SupportTheme.colors.mutedInk,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactComposerTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = SupportTheme.colors.mutedInk, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = SupportTheme.colors.mutedInk,
            maxLines = 1,
        )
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Send options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            dev.soul.support.ui.components.SettingsListRow(
                title = "Send reply",
                subtitle = "Visible to the player",
                icon = Icons.AutoMirrored.Filled.Send,
                tone = Tone.INFO,
                onClick = { onDismiss(); onSendPlain() },
            )
            if (canResolve) {
                dev.soul.support.ui.components.SettingsListRow(
                    title = "Send and resolve",
                    subtitle = "Choose an outcome before sending",
                    icon = Icons.Default.Lock,
                    tone = Tone.SUCCESS,
                    onClick = { onDismiss(); onSendAndResolve() },
                )
            }
            if (canTriage) {
                dev.soul.support.ui.components.SettingsListRow(
                    title = "Send as triage",
                    subtitle = "Do not take a new claim",
                    icon = Icons.AutoMirrored.Filled.Reply,
                    tone = Tone.NEUTRAL,
                    onClick = { onDismiss(); onSendAsTriage() },
                )
            }
            dev.soul.support.ui.components.SettingsListRow(
                title = "Ask if fixed",
                subtitle = "Includes the server fix prompt",
                icon = Icons.Default.NoteAdd,
                tone = Tone.INFO,
                onClick = { onDismiss(); onAskIfFixed() },
            )
            dev.soul.support.ui.components.SettingsListRow(
                title = "Insert a macro",
                subtitle = "Preview rendered text and side effects",
                icon = Icons.Default.Bolt,
                tone = Tone.FROST,
                showDivider = false,
                onClick = { onDismiss(); onInsertMacro() },
            )
        }
    }
}
