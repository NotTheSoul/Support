package dev.soul.support.ui.access

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.soul.support.R
import dev.soul.support.core.network.BackendEnvironment
import dev.soul.support.core.session.AuthState
import dev.soul.support.ui.components.InfoBanner
import dev.soul.support.ui.components.PrimaryPillButton
import dev.soul.support.ui.components.SecondaryPillButton
import dev.soul.support.ui.components.Tone
import dev.soul.support.ui.components.toneColors
import dev.soul.support.ui.theme.JetBrainsMonoFontFamily
import dev.soul.support.ui.theme.SupportTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessGateHost(
    authState: AuthState,
    selectedEnvironment: BackendEnvironment,
    onSelectEnvironment: (BackendEnvironment) -> Unit,
    onSignInClick: () -> Unit,
    onDeviceCodeSignInClick: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onCancelAuth: () -> Unit,
    onRecheckAccess: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    val context = LocalContext.current
    var showEnvSheet by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (authState) {
                    AuthState.SignedOut -> {
                        GateBadge(icon = Icons.Default.AcUnit, tone = Tone.INFO)
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(R.string.gate_sign_in_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryPillButton(
                            text = stringResource(R.string.gate_sign_in_button),
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = onSignInClick,
                            testTag = "sign_in_microsoft_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryPillButton(
                            text = stringResource(R.string.gate_sign_in_code_button),
                            onClick = onDeviceCodeSignInClick,
                            testTag = "sign_in_device_code_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = { showEnvSheet = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("environment_selector_button"),
                        ) {
                            Text(
                                text = selectedEnvironment.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = SupportTheme.colors.mutedInk,
                            )
                        }
                    }

                    is AuthState.Authorizing -> {
                        GateBadge(icon = Icons.Default.VerifiedUser, tone = Tone.INFO)
                        Text(
                            text = "Signing in with Microsoft",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = authState.statusNote
                                ?: "Complete Microsoft sign-in in your trusted system browser for ${authState.env.label}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        SecondaryPillButton(
                            text = "Cancel",
                            onClick = onCancelAuth,
                            testTag = "cancel_auth_button",
                            modifier = Modifier.fillMaxWidth(0.65f),
                        )
                    }

                    is AuthState.DeviceCodeReady -> {
                        var copied by remember(authState.userCode) { mutableStateOf(false) }
                        GateBadge(icon = Icons.Default.Key, tone = Tone.INFO)
                        Text(
                            text = "Enter code at Microsoft",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Open ${authState.verificationUri.removePrefix("https://")} and enter this code using the Microsoft account linked to your Minecraft staff profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        Surface(
                            color = SupportTheme.colors.surfaceAlt,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = authState.userCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 3.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Microsoft code", authState.userCode))
                                        copied = true
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("copy_device_code_button"),
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                        contentDescription = if (copied) "Copied" else "Copy code",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(if (copied) "Code copied" else "Copy code")
                                }
                            }
                        }
                        PrimaryPillButton(
                            text = "Open Microsoft sign-in",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = { onOpenExternalUrl(authState.verificationUri) },
                            testTag = "open_device_login_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Waiting for approval…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SupportTheme.colors.mutedInk,
                            )
                        }
                        SecondaryPillButton(
                            text = "Cancel",
                            onClick = onCancelAuth,
                            testTag = "cancel_device_code_button",
                            modifier = Modifier.fillMaxWidth(0.65f),
                        )
                    }

                    is AuthState.VerifyingIdentity, is AuthState.VerifyingAccess -> {
                        GateBadge(icon = Icons.Default.VerifiedUser, tone = Tone.INFO)
                        Text(
                            text = stringResource(R.string.gate_checking_access_title),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(R.string.gate_checking_access_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        SecondaryPillButton(
                            text = "Cancel",
                            onClick = onSwitchAccount,
                            testTag = "cancel_verify_button",
                            modifier = Modifier.fillMaxWidth(0.65f),
                        )
                    }

                    is AuthState.Denied -> {
                        GateBadge(icon = Icons.Default.Lock, tone = Tone.NOTE)
                        Text(
                            text = stringResource(R.string.gate_access_required_title),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = authState.reason.ifBlank { stringResource(R.string.gate_access_required_body) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        PrimaryPillButton(
                            text = "Switch account",
                            onClick = onSwitchAccount,
                            testTag = "switch_account_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryPillButton(
                            text = "Check again",
                            onClick = onRecheckAccess,
                            testTag = "check_again_button",
                            modifier = Modifier.fillMaxWidth(0.65f),
                        )
                    }

                    AuthState.Cancelled -> {
                        GateBadge(icon = Icons.Default.AcUnit, tone = Tone.NEUTRAL)
                        Text(
                            text = "Sign-in cancelled",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "No session was created. Start again when you are ready.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        PrimaryPillButton(
                            text = stringResource(R.string.gate_sign_in_button),
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = onSignInClick,
                            testTag = "retry_sign_in_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryPillButton(
                            text = stringResource(R.string.gate_sign_in_code_button),
                            onClick = onDeviceCodeSignInClick,
                            testTag = "retry_device_code_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is AuthState.LockedNeedsVerification -> {
                        GateBadge(icon = Icons.Default.Refresh, tone = Tone.NOTE)
                        Text(
                            text = "Verification needed",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = authState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        PrimaryPillButton(
                            text = "Check access again",
                            onClick = onRecheckAccess,
                            testTag = "recheck_access_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryPillButton(
                            text = "Sign out",
                            onClick = onSwitchAccount,
                            testTag = "sign_out_locked_button",
                            modifier = Modifier.fillMaxWidth(0.65f),
                        )
                    }

                    is AuthState.ServiceUnavailable -> {
                        GateBadge(icon = Icons.Default.CloudOff, tone = Tone.DANGER)
                        Text(
                            text = "Sign-in didn’t finish",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = authState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        if (authState.suggestDeviceCode) {
                            InfoBanner(
                                title = "Tip",
                                text = "If Microsoft didn’t return to the app automatically, tap Sign in with a code below.",
                                tone = Tone.INFO,
                            )
                            PrimaryPillButton(
                                text = stringResource(R.string.gate_sign_in_code_button),
                                icon = Icons.Default.Key,
                                onClick = onDeviceCodeSignInClick,
                                testTag = "fallback_device_code_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            SecondaryPillButton(
                                text = "Try browser again",
                                onClick = onSignInClick,
                                testTag = "retry_unavailable_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            PrimaryPillButton(
                                text = "Try again",
                                onClick = onSignInClick,
                                testTag = "retry_unavailable_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            SecondaryPillButton(
                                text = stringResource(R.string.gate_sign_in_code_button),
                                onClick = onDeviceCodeSignInClick,
                                testTag = "alt_device_code_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        TextButton(
                            onClick = { showEnvSheet = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Environment: ${selectedEnvironment.label}", color = SupportTheme.colors.mutedInk)
                        }
                    }

                    is AuthState.Expired -> {
                        GateBadge(icon = Icons.Default.Schedule, tone = Tone.NOTE)
                        Text(
                            text = "Session ended",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = authState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SupportTheme.colors.mutedInk,
                            textAlign = TextAlign.Center,
                        )
                        PrimaryPillButton(
                            text = stringResource(R.string.gate_sign_in_button),
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = onSignInClick,
                            testTag = "sign_in_again_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryPillButton(
                            text = stringResource(R.string.gate_sign_in_code_button),
                            onClick = onDeviceCodeSignInClick,
                            testTag = "sign_in_again_code_button",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is AuthState.Authorized -> Unit
                }
            }
        }
    }

    if (showEnvSheet) {
        ModalBottomSheet(onDismissRequest = { showEnvSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Select environment", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Only approved Polyfrost HTTPS origins are permitted. Changing environments clears your session.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SupportTheme.colors.mutedInk,
                )
                Spacer(Modifier.height(4.dp))
                BackendEnvironment.entries.forEach { env ->
                    val selected = env == selectedEnvironment
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) SupportTheme.colors.selectedSurface else MaterialTheme.colorScheme.background)
                            .clickable(role = Role.RadioButton) {
                                onSelectEnvironment(env)
                                showEnvSheet = false
                            }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                env.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                env.host,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SupportTheme.colors.mutedInk,
                            )
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    HorizontalDivider(color = SupportTheme.colors.divider)
                }
            }
        }
    }
}

@Composable
private fun GateBadge(icon: ImageVector, tone: Tone) {
    val (bg, fg) = toneColors(tone)
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(36.dp))
    }
}
