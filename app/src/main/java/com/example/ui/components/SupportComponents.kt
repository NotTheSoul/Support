package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.DiscordText
import com.example.core.model.MarkdownBlock
import com.example.core.model.MarkdownSpan
import com.example.core.model.SupportChannel
import com.example.core.model.TicketOwnership
import com.example.core.model.TicketStatus
import com.example.core.model.TicketSummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SupportTheme
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val MARKDOWN_TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault())

enum class Tone { NEUTRAL, INFO, NOTE, FROST, SUCCESS, DANGER }

@Composable
fun ChannelIcon(
    channel: SupportChannel,
    tint: Color = SupportTheme.colors.mutedInk,
    sizeDp: Int = 13,
    modifier: Modifier = Modifier,
) {
    when (channel) {
        SupportChannel.DISCORD -> Icon(
            painter = painterResource(id = R.drawable.ic_channel_discord),
            contentDescription = "Discord",
            tint = tint,
            modifier = modifier.size(sizeDp.dp),
        )
        SupportChannel.PANEL -> Icon(
            imageVector = Icons.Default.Public,
            contentDescription = "Panel",
            tint = tint,
            modifier = modifier.size(sizeDp.dp),
        )
        SupportChannel.INGAME -> Icon(
            imageVector = Icons.Default.SportsEsports,
            contentDescription = "In game",
            tint = tint,
            modifier = modifier.size(sizeDp.dp),
        )
        SupportChannel.LAUNCHER -> Icon(
            imageVector = Icons.Default.RocketLaunch,
            contentDescription = "Launcher",
            tint = tint,
            modifier = modifier.size(sizeDp.dp),
        )
        SupportChannel.UNKNOWN -> Unit
    }
}

@Composable
fun toneColors(tone: Tone): Pair<Color, Color> {
    val s = SupportTheme.colors
    return when (tone) {
        Tone.NEUTRAL -> s.surfaceAlt to s.mutedInk
        Tone.INFO -> s.selectedSurface to s.selectedInk
        Tone.NOTE -> s.noteSurface to s.noteInk
        Tone.FROST -> s.frostSurface to s.frostInk
        Tone.SUCCESS -> s.successSurface to s.successInk
        Tone.DANGER -> s.dangerSurface to s.dangerInk
    }
}

@Composable
fun StatusBadge(
    text: String,
    tone: Tone = Tone.NEUTRAL,
    icon: ImageVector? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = toneColors(tone)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
            .background(bg)
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 3.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 11.dp else 13.dp))
        }
        Text(
            text = text,
            style = if (compact) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun InfoBanner(
    text: String,
    tone: Tone = Tone.INFO,
    title: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = toneColors(tone)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null || !title.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                }
                if (!title.isNullOrBlank()) {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = fg)
                }
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = fg)
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = SupportTheme.colors.mutedInk,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun SettingsListRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: Tone = Tone.INFO,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
    testTag: String? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) {
                val (bg, fg) = toneColors(tone)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SupportTheme.colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                trailing()
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = SupportTheme.colors.mutedInk, modifier = Modifier.size(18.dp))
            }
        }
        if (showDivider) {
            HorizontalDivider(color = SupportTheme.colors.divider)
        }
    }
}

@Composable
fun AvatarInitials(
    name: String?,
    tone: Tone = Tone.INFO,
    sizeDp: Int = 34,
) {
    val (bg, fg) = toneColors(tone)
    val radiusPct = SupportTheme.config.avatarRadiusPercent.coerceIn(0, 50)
    val cornerDp = (sizeDp * radiusPct / 100f).dp
    val initials = remember(name) {
        val parts = name.orEmpty().trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = when {
                    sizeDp >= 52 -> 18.sp
                    sizeDp <= 32 -> 11.sp
                    else -> 12.sp
                },
            ),
            color = fg,
        )
    }
}

fun statusTone(status: TicketStatus): Tone = when (status) {
    TicketStatus.OPEN -> Tone.SUCCESS
    TicketStatus.PENDING, TicketStatus.ON_HOLD -> Tone.NOTE
    TicketStatus.RESOLVED -> Tone.INFO
    TicketStatus.CLOSED, TicketStatus.UNKNOWN -> Tone.NEUTRAL
}

fun priorityLabel(priority: Int): Pair<String, Tone>? = when {
    priority >= 3 -> "Urgent" to Tone.DANGER
    priority == 2 -> "High" to Tone.NOTE
    priority == 1 -> "Low" to Tone.NEUTRAL
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TicketListRow(
    ticket: TicketSummary,
    now: Instant,
    selected: Boolean = false,
    onEditLabels: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) SupportTheme.colors.selectedSurface else Color.Transparent
    val priorityBadge = priorityLabel(ticket.priority)
    val ownerBadge: Pair<String, Tone> = when {
        ticket.escalatedAt != null -> "Escalated" to Tone.FROST
        ticket.ownership == TicketOwnership.AGENT -> "Frost" to Tone.FROST
        ticket.ownership == TicketOwnership.UP_FOR_GRABS -> "Unclaimed" to Tone.NEUTRAL
        !ticket.assigneeName.isNullOrBlank() -> ticket.assigneeName to Tone.INFO
        else -> ticket.ownership.label to Tone.INFO
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 12.dp, end = if (onEditLabels != null) 4.dp else 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.padding(top = 2.dp)) {
                AvatarInitials(
                    name = ticket.contactName ?: ticket.number.toString(),
                    sizeDp = 32,
                    tone = when {
                        ticket.escalatedAt != null || ticket.ownership == TicketOwnership.AGENT -> Tone.FROST
                        ticket.unreachable -> Tone.DANGER
                        else -> Tone.INFO
                    },
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Title + age + unread dot on one crisp row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = ticket.subject,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (ticket.unread) FontWeight.SemiBold else FontWeight.Medium,
                            lineHeight = 18.sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (ticket.unread) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        text = formatRelativeAge(now, ticket.upForGrabsSince ?: ticket.updatedAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = SupportTheme.colors.mutedInk,
                    )
                }

                // Meta line with channel icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "${ticket.number} · ${ticket.contactName ?: "Player"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = SupportTheme.colors.mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ChannelIcon(
                        channel = ticket.source,
                        tint = SupportTheme.colors.mutedInk,
                        sizeDp = 13,
                    )
                }

                // Compact tags / status / owner / category / priority strip
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(top = 1.dp),
                ) {
                    StatusBadge(ticket.status.label, statusTone(ticket.status), compact = true)
                    StatusBadge(ownerBadge.first, ownerBadge.second, compact = true)
                    if (priorityBadge != null) {
                        StatusBadge(priorityBadge.first, priorityBadge.second, compact = true)
                    }
                    if (!ticket.category.isNullOrBlank()) {
                        StatusBadge(ticket.category.replace('_', ' '), Tone.NEUTRAL, compact = true)
                    }
                    when {
                        ticket.playerSaysSolved -> StatusBadge("Solved?", Tone.SUCCESS, compact = true)
                        ticket.unreachable -> StatusBadge("Unreachable", Tone.DANGER, compact = true)
                        ticket.hasDraftReady -> StatusBadge("Draft", Tone.FROST, compact = true)
                        ticket.handoverRequests.isNotEmpty() -> StatusBadge("Handover", Tone.NOTE, compact = true)
                        ticket.releasesAt != null && Duration.between(now, ticket.releasesAt).toHours() <= 2 -> {
                            StatusBadge("Rel. ${formatRelativeFuture(now, ticket.releasesAt)}", Tone.NOTE, compact = true)
                        }
                    }
                    ticket.tags.take(3).forEach { tag ->
                        StatusBadge("#$tag", Tone.NEUTRAL, compact = true)
                    }
                    if (ticket.tags.size > 3) {
                        StatusBadge("+${ticket.tags.size - 3}", Tone.NEUTRAL, compact = true)
                    }
                }
            }
            if (onEditLabels != null) {
                IconButton(
                    onClick = onEditLabels,
                    modifier = Modifier.testTag("ticket_row_labels_${ticket.number.value}"),
                ) {
                    Icon(
                        Icons.Default.LocalOffer,
                        contentDescription = "Edit tags and status",
                        tint = SupportTheme.colors.mutedInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = SupportTheme.colors.divider)
    }
}

@Composable
fun SkeletonTicketList(count: Int = 6, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(count) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val avatarCorner = (32f * SupportTheme.config.avatarRadiusPercent.coerceIn(0, 50) / 100f).dp
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(avatarCorner))
                        .background(SupportTheme.colors.selectedSurface),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((0.86f - (idx % 3) * 0.12f))
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SupportTheme.colors.divider),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.50f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SupportTheme.colors.surfaceAlt),
                    )
                }
            }
            HorizontalDivider(color = SupportTheme.colors.divider)
        }
    }
}

@Composable
fun EmptyOrErrorPane(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Default.Inbox,
    tone: Tone = Tone.INFO,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = toneColors(tone)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SupportTheme.colors.mutedInk,
            textAlign = TextAlign.Center,
        )
        if (primaryLabel != null && onPrimary != null) {
            Button(
                onClick = onPrimary,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.heightIn(min = 44.dp).fillMaxWidth(0.75f),
            ) {
                Text(primaryLabel)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            OutlinedButton(
                onClick = onSecondary,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Text(secondaryLabel)
            }
        }
    }
}

@Composable
fun ErrorInlineCard(message: String, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    InfoBanner(
        title = "Couldn’t load",
        text = message,
        tone = Tone.DANGER,
        icon = Icons.Default.ErrorOutline,
        actionLabel = if (onRetry != null) "Retry" else null,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
fun OfflineBanner(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    InfoBanner(
        title = "Live updates paused",
        text = message,
        tone = Tone.NOTE,
        icon = Icons.Default.CloudOff,
        actionLabel = "Retry now",
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false,
    icon: ImageVector? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = if (destructive) {
        ButtonDefaults.buttonColors(
            containerColor = SupportTheme.colors.dangerInk,
            contentColor = MaterialTheme.colorScheme.background,
        )
    } else {
        ButtonDefaults.buttonColors()
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .heightIn(min = 44.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .heightIn(min = 44.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun FieldDisplayBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, SupportTheme.colors.divider, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SupportTheme.colors.mutedInk)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun SafeDiscordText(
    content: String,
    color: Color = MaterialTheme.colorScheme.onBackground,
    linkColor: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    onLinkClick: ((String) -> Unit)? = null,
) {
    val uriHandler = LocalUriHandler.current
    val codeBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    val quoteBarColor = SupportTheme.colors.mutedInk.copy(alpha = 0.55f)
    val blocks = remember(content) { DiscordText.parseMarkdownBlocks(content) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(codeBg)
                            .border(0.5.dp, SupportTheme.colors.divider, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (!block.language.isNullOrBlank()) {
                                Text(
                                    text = block.language,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = SupportTheme.colors.mutedInk,
                                )
                            }
                            Text(
                                text = block.code,
                                style = style.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                ),
                                color = color,
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                }

                is MarkdownBlock.Heading -> {
                    val sizeSp = when (block.level) {
                        1 -> style.fontSize * 1.18f
                        2 -> style.fontSize * 1.10f
                        else -> style.fontSize * 1.03f
                    }
                    val annotated = remember(block.spans, color, linkColor, codeBg) {
                        buildMarkdownAnnotated(block.spans, color, linkColor, codeBg, uriHandler::openUri, onLinkClick)
                    }
                    Text(
                        text = annotated,
                        style = style.copy(fontSize = sizeSp, fontWeight = FontWeight.Bold),
                    )
                }

                is MarkdownBlock.Quote -> {
                    val annotated = remember(block.spans, color, linkColor, codeBg) {
                        buildMarkdownAnnotated(block.spans, color.copy(alpha = 0.88f), linkColor, codeBg, uriHandler::openUri, onLinkClick)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawLine(
                                    color = quoteBarColor,
                                    start = Offset(2.dp.toPx(), 2.dp.toPx()),
                                    end = Offset(2.dp.toPx(), size.height - 2.dp.toPx()),
                                    strokeWidth = 2.5.dp.toPx(),
                                )
                            }
                            .padding(start = 10.dp, top = 1.dp, bottom = 1.dp),
                    ) {
                        Text(text = annotated, style = style)
                    }
                }

                is MarkdownBlock.BulletItem -> {
                    val annotated = remember(block.spans, color, linkColor, codeBg) {
                        buildMarkdownAnnotated(block.spans, color, linkColor, codeBg, uriHandler::openUri, onLinkClick)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text("•", style = style.copy(fontWeight = FontWeight.Bold), color = color)
                        Text(text = annotated, style = style, modifier = Modifier.weight(1f))
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    val annotated = remember(block.spans, color, linkColor, codeBg) {
                        buildMarkdownAnnotated(block.spans, color, linkColor, codeBg, uriHandler::openUri, onLinkClick)
                    }
                    Text(text = annotated, style = style)
                }
            }
        }
    }
}

private fun buildMarkdownAnnotated(
    spans: List<MarkdownSpan>,
    baseColor: Color,
    linkColor: Color,
    codeBg: Color,
    openUri: (String) -> Unit,
    onLinkClick: ((String) -> Unit)?,
): AnnotatedString = buildAnnotatedString {
    val timeFmt = MARKDOWN_TIME_FMT
    for (span in spans) {
        when (span) {
            is MarkdownSpan.StyledText -> {
                val deco = when {
                    span.underline && span.strikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                    span.underline -> TextDecoration.Underline
                    span.strikethrough -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                withStyle(
                    SpanStyle(
                        color = baseColor,
                        fontWeight = if (span.bold) FontWeight.Bold else null,
                        fontStyle = if (span.italic) FontStyle.Italic else null,
                        textDecoration = deco,
                        fontFamily = if (span.code) JetBrainsMonoFontFamily else null,
                        background = if (span.code) codeBg else Color.Unspecified,
                    ),
                ) {
                    append(span.text)
                }
            }

            is MarkdownSpan.Link -> {
                val safe = DiscordText.isSafeExternalUrl(span.url)
                if (safe) {
                    val linkStyle = TextLinkStyles(
                        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    )
                    withLink(
                        LinkAnnotation.Url(
                            url = span.url,
                            styles = linkStyle,
                            linkInteractionListener = {
                                if (onLinkClick != null) onLinkClick(span.url)
                                else runCatching { openUri(span.url) }
                            },
                        ),
                    ) {
                        append(span.label)
                    }
                } else {
                    withStyle(SpanStyle(color = baseColor)) { append(span.label) }
                }
            }

            is MarkdownSpan.Mention -> {
                withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) {
                    append(span.display)
                }
            }

            is MarkdownSpan.Emoji -> append(":${span.name}:")
            is MarkdownSpan.Timestamp -> append(timeFmt.format(Instant.ofEpochSecond(span.epochSeconds)))
        }
    }
}

@Composable
fun TonalPanel(
    modifier: Modifier = Modifier,
    tone: Tone = Tone.NEUTRAL,
    content: @Composable () -> Unit,
) {
    val (bg, _) = toneColors(tone)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(modifier = Modifier.padding(14.dp)) { content() }
    }
}

@Composable
fun StaffOnlyLockBadge(label: String = "Staff only") {
    StatusBadge(text = label, tone = Tone.NOTE, icon = Icons.Default.Lock)
}

@Composable
fun WarningBanner(text: String, modifier: Modifier = Modifier) {
    InfoBanner(text = text, tone = Tone.NOTE, icon = Icons.Default.WarningAmber, modifier = modifier)
}

fun formatRelativeAge(now: Instant, then: Instant): String {
    val secs = Duration.between(then, now).seconds.coerceAtLeast(0L)
    return when {
        secs < 60 -> "now"
        secs < 3600 -> "${secs / 60}m"
        secs < 86_400 -> "${secs / 3600}h"
        else -> "${secs / 86_400}d"
    }
}

fun formatRelativeFuture(now: Instant, target: Instant): String {
    val mins = Duration.between(now, target).toMinutes()
    return when {
        mins <= 0 -> "soon"
        mins < 60 -> "in ${mins}m"
        mins < 1440 -> "in ${mins / 60}h"
        else -> "in ${mins / 1440}d"
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MiB", bytes / (1024.0 * 1024.0))
}
