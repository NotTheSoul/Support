package com.example.ui.ticket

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ComposerAudience
import com.example.core.model.StagedDraft
import com.example.core.model.StagedImage
import com.example.core.model.TicketDetail
import com.example.core.model.TicketOwnership
import com.example.ui.components.InfoBanner
import com.example.ui.components.StatusBadge
import com.example.ui.components.Tone
import com.example.ui.theme.SupportTheme
import java.util.UUID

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
    onSelectAudience: (ComposerAudience) -> Unit,
    onTextChange: (String) -> Unit,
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

    val (audienceBg, audienceFg) = when (audience) {
        ComposerAudience.REPLY -> SupportTheme.colors.selectedSurface to SupportTheme.colors.selectedInk
        ComposerAudience.NOTE -> SupportTheme.colors.noteSurface to SupportTheme.colors.noteInk
        ComposerAudience.WHISPER -> SupportTheme.colors.frostSurface to SupportTheme.colors.frostInk
    }

    val playerLabel = detail.contact?.displayName ?: "the player"
    val audienceHint = when (audience) {
        ComposerAudience.REPLY -> if (detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage) {
            "$playerLabel can see this · Replying claims this ticket"
        } else {
            "$playerLabel can see this"
        }
        ComposerAudience.NOTE -> "Staff only · Hidden from $playerLabel"
        ComposerAudience.WHISPER -> "${detail.personaName} and staff · Hidden from $playerLabel"
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = SupportTheme.colors.divider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Audience selector bar (Reply / Note / Whisper)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .clickable(role = Role.Tab) { onSelectAudience(aud) }
                                .testTag("composer_tab_${aud.name.lowercase()}")
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = aud.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Staged images strip
                if (draft.stagedImages.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                modifier = Modifier.clickable { onRemoveImage(img.localId) },
                            )
                        }
                    }
                }

                // Text field with explicit written audience hint inside supporting text
                OutlinedTextField(
                    value = draft.text,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            when (audience) {
                                ComposerAudience.REPLY -> "Write a reply…"
                                ComposerAudience.NOTE -> "Add an internal note…"
                                ComposerAudience.WHISPER -> "Guide ${detail.personaName}…"
                            },
                        )
                    },
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = audienceHint,
                                color = if (audience == ComposerAudience.NOTE) SupportTheme.colors.noteInk else SupportTheme.colors.mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$codePoints/$MAX_CODE_POINTS",
                                color = if (codePoints > MAX_CODE_POINTS) SupportTheme.colors.dangerInk else SupportTheme.colors.mutedInk,
                            )
                        }
                    },
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("composer_text_input"),
                )

                // Tool row + labeled send pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (audience == ComposerAudience.REPLY && detail.access.manage) {
                        IconButton(
                            onClick = {
                                if (draft.stagedImages.size >= MAX_IMAGES) {
                                    onError("Maximum $MAX_IMAGES images per message.")
                                } else {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("composer_attach_button"),
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = "Attach image")
                        }
                        IconButton(
                            onClick = onOpenMacros,
                            modifier = Modifier.testTag("composer_macro_button"),
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = "Insert macro")
                        }
                        IconButton(
                            onClick = onOpenRequestFiles,
                            modifier = Modifier.testTag("composer_request_files_button"),
                        ) {
                            Icon(Icons.Default.NoteAdd, contentDescription = "Request diagnostic files")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    val sendLabel = when {
                        sending -> "Sending…"
                        audience == ComposerAudience.REPLY && detail.summary.ownership == TicketOwnership.UP_FOR_GRABS && detail.access.manage -> "Reply & claim"
                        else -> audience.buttonLabel
                    }
                    Button(
                        onClick = onSend,
                        enabled = canSend,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (audience) {
                                ComposerAudience.NOTE -> SupportTheme.colors.noteInk
                                ComposerAudience.WHISPER -> SupportTheme.colors.frostInk
                                ComposerAudience.REPLY -> MaterialTheme.colorScheme.primary
                            },
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("composer_send_button"),
                    ) {
                        if (sending) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(sendLabel, maxLines = 1)
                    }
                    if (audience == ComposerAudience.REPLY && detail.access.manage) {
                        IconButton(
                            onClick = onOpenSendOptions,
                            modifier = Modifier.testTag("composer_send_options_button"),
                        ) {
                            Icon(Icons.Default.ExpandMore, contentDescription = "More send options")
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Send options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            com.example.ui.components.SettingsListRow(
                title = "Send reply",
                subtitle = "Visible to the player",
                icon = Icons.AutoMirrored.Filled.Send,
                tone = Tone.INFO,
                onClick = { onDismiss(); onSendPlain() },
            )
            if (canResolve) {
                com.example.ui.components.SettingsListRow(
                    title = "Send and resolve",
                    subtitle = "Choose an outcome before sending",
                    icon = Icons.Default.Lock,
                    tone = Tone.SUCCESS,
                    onClick = { onDismiss(); onSendAndResolve() },
                )
            }
            if (canTriage) {
                com.example.ui.components.SettingsListRow(
                    title = "Send as triage",
                    subtitle = "Do not take a new claim",
                    icon = Icons.AutoMirrored.Filled.Reply,
                    tone = Tone.NEUTRAL,
                    onClick = { onDismiss(); onSendAsTriage() },
                )
            }
            com.example.ui.components.SettingsListRow(
                title = "Ask if fixed",
                subtitle = "Includes the server fix prompt",
                icon = Icons.Default.NoteAdd,
                tone = Tone.INFO,
                onClick = { onDismiss(); onAskIfFixed() },
            )
            com.example.ui.components.SettingsListRow(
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
