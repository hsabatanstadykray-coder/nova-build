package com.novabuild.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NetworkAvatar
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaDialogState
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun GitHubConnectScreen(
    connectedUser: GitHubUser?,
    previewUser: GitHubUser?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onVerifyToken: (String, Boolean) -> Unit,
    onRequestConfirmDialog: (NovaDialogState) -> Unit,
    onDisconnect: () -> Unit,
    onOpenRepos: () -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val ghAccent = Color(0xFFA855F7)

    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    val activeUser = connectedUser ?: previewUser

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.githubConnectTitle,
                showBack = true,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = ghAccent) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(ghAccent.copy(alpha = 0.16f))
                                .border(1.5.dp, ghAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = ghAccent, modifier = Modifier.size(38.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = strings.githubConnectTitle,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.githubConnectDesc,
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                if (activeUser != null) {
                    GlowCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (connectedUser != null) palette.success else ghAccent
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NetworkAvatar(url = activeUser.avatarUrl, fallbackLetter = activeUser.login, size = 54.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(activeUser.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("@${activeUser.login}", color = palette.accent, fontSize = 13.sp)
                                    if (activeUser.email.isNotBlank()) {
                                        Text(activeUser.email, color = palette.textSecondary, fontSize = 12.sp)
                                    }
                                }
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (connectedUser != null) palette.success else ghAccent
                                )
                            }
                            InfoLine(strings.tokenType, activeUser.tokenType)
                            InfoLine(strings.permissions, activeUser.scopes.joinToString(", "))
                            InfoLine(
                                label = "Status",
                                value = if (connectedUser != null) "${strings.connected} (Keystore Encrypted)" else "Verified (Not Saved)"
                            )
                            if (connectedUser != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NeonButton(
                                        text = strings.githubRepos,
                                        onClick = onOpenRepos,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlineNeonButton(
                                        text = strings.disconnectAccount,
                                        icon = Icons.Rounded.LinkOff,
                                        borderColor = palette.error,
                                        onClick = {
                                            onRequestConfirmDialog(
                                                NovaDialogState(
                                                    title = strings.disconnectAccount,
                                                    message = "Remove encrypted GitHub token from this device?",
                                                    kind = DialogKind.WARNING,
                                                    isDestructive = true,
                                                    confirmLabel = strings.disconnectAccount,
                                                    onConfirm = {
                                                        tokenInput = ""
                                                        onDisconnect()
                                                    }
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = strings.patLabel,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            placeholder = {
                                Text(
                                    if (connectedUser != null) "•••••••••••••••••••• (Saved securely)" else strings.patPlaceholder,
                                    color = palette.textSecondary
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = palette.accent
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.accent.copy(alpha = 0.4f),
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isLoading) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlineNeonButton(
                                text = strings.verifyToken,
                                icon = Icons.Rounded.VerifiedUser,
                                enabled = tokenInput.isNotBlank() && !isLoading,
                                onClick = { onVerifyToken(tokenInput, false) },
                                modifier = Modifier.weight(1f)
                            )
                            NeonButton(
                                text = strings.connectAccount,
                                icon = Icons.Rounded.Lock,
                                enabled = tokenInput.isNotBlank() && !isLoading,
                                onClick = {
                                    val value = tokenInput
                                    tokenInput = "" // Clear input from UI state immediately after submit
                                    onVerifyToken(value, true)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.info) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.info, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.sectionSecurity, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Text(strings.tokenSecurityNote, color = palette.textSecondary, fontSize = 12.sp)
                        Text(strings.requiredScopesInfo, color = palette.textSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun InfoLine(label: String, value: String) {
    val palette = LocalNovaPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = palette.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.width(12.dp))
        Text(value.ifBlank { "—" }, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
