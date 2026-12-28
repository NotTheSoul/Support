package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.model.DiscordText
import com.example.core.model.DiscordToken
import com.example.core.model.TicketSummary
import com.example.ui.theme.SupportTheme
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class Tone { NEUTRAL, INFO, NOTE, FROST, SUCCESS, DANGER }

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
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = toneColors(tone)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            }
            if (!title.isNullOrBlank()) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = fg)
            }
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg)
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actionLabel, color = fg, fontWeight = FontWeight.SemiBold)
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
            .padding(top = 18.dp, bottom = 6.dp),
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
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
                .heightIn(min = 60.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                val (bg, fg) = toneColors(tone)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onBackground)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SupportTheme.colors.mutedInk)
                }
            }
            if (trailing != null) {
                trailing()
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = SupportTheme.colors.mutedInk, modifier = Modifier.size(20.dp))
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
    sizeDp: Int = 40,
) {
    val (bg, fg) = toneColors(tone)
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
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = fg)
    }
}

@Composable
fun TicketListRow(
    ticket: TicketSummary,
    now: Instant,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) SupportTheme.colors.selectedSurface else Color.Transparent
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AvatarInitials(
                name = ticket.contactName ?: ticket.number.toString(),
                tone = when {
                    ticket.escalatedAt != null -> Tone.FROST
                    ticket.ownership.wire == "agent" -> Tone.FROST
                    ticket.unreachable -> Tone.DANGER
                    else -> Tone.INFO
                },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = ticket.subject,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (ticket.unread) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${ticket.number} · ${ticket.contactName ?: "Player"} · ${ticket.source.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SupportTheme.colors.mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        ticket.playerSaysSolved -> StatusBadge("Player says solved", Tone.SUCCESS)
                        ticket.unreachable -> StatusBadge("Unreachable", Tone.DANGER)
                        ticket.hasDraftReady -> StatusBadge("Draft ready", Tone.FROST)
                        ticket.handoverRequests.isNotEmpty() -> StatusBadge("Handover requested", Tone.NOTE)
                        ticket.escalatedAt != null -> StatusBadge("Escalated", Tone.FROST)
                        ticket.releasesAt != null && Duration.between(now, ticket.releasesAt).toHours() <= 2 -> {
                            StatusBadge("Releases ${formatRelativeFuture(now, ticket.releasesAt)}", Tone.NOTE)
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = formatRelativeAge(now, ticket.upForGrabsSince ?: ticket.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = SupportTheme.colors.mutedInk,
                )
                if (ticket.unread) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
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
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SupportTheme.colors.selectedSurface),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((0.88f - (idx % 3) * 0.12f))
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SupportTheme.colors.divider),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(11.dp)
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
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(32.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SupportTheme.colors.mutedInk,
            textAlign = TextAlign.Center,
        )
        if (primaryLabel != null && onPrimary != null) {
            Button(
                onClick = onPrimary,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth(0.75f),
            ) {
                Text(primaryLabel)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            OutlinedButton(
                onClick = onSecondary,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.heightIn(min = 48.dp),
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
        shape = RoundedCornerShape(28.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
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
        shape = RoundedCornerShape(28.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SupportTheme.colors.mutedInk)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun SafeDiscordText(
    content: String,
    color: Color = MaterialTheme.colorScheme.onBackground,
    linkColor: Color = MaterialTheme.colorScheme.primary,
    onLinkClick: ((String) -> Unit)? = null,
) {
    val tokens = remember(content) { DiscordText.tokenize(content) }
    val annotated = remember(tokens, color, linkColor) {
        buildAnnotatedString {
            for (token in tokens) {
                when (token) {
                    is DiscordToken.Text -> withStyle(SpanStyle(color = color)) { append(token.text) }
                    is DiscordToken.Link -> {
                        val host = DiscordText.hostOf(token.url) ?: "link"
                        withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) {
                            append(token.url)
                        }
                        if (token.url.length > 60) {
                            withStyle(SpanStyle(color = color.copy(alpha = 0.7f))) { append(" ($host)") }
                        }
                    }
                    is DiscordToken.UserMention -> withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) { append("@user-${token.id.takeLast(4)}") }
                    is DiscordToken.RoleMention -> withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) { append("@role") }
                    is DiscordToken.ChannelMention -> withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) { append("#channel") }
                    is DiscordToken.Emoji -> append(":${token.name}:")
                    is DiscordToken.Timestamp -> {
                        val fmt = DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault())
                        append(fmt.format(Instant.ofEpochSecond(token.epochSeconds)))
                    }
                }
            }
        }
    }
    SelectionContainer {
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge,
            modifier = if (onLinkClick != null) {
                Modifier
            } else Modifier,
        )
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
        shape = RoundedCornerShape(18.dp),
    ) {
        Box(modifier = Modifier.padding(16.dp)) { content() }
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
