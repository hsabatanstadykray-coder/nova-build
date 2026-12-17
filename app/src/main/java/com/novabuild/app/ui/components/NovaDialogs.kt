package com.novabuild.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.UploadProgressState
import com.novabuild.app.ui.theme.LocalNovaPalette

enum class DialogKind { INFO, SUCCESS, WARNING, ERROR }

data class NovaDialogState(
    val title: String,
    val message: String,
    val kind: DialogKind = DialogKind.INFO,
    val confirmLabel: String? = null,
    val cancelLabel: String? = null,
    val isDestructive: Boolean = false,
    val onConfirm: (() -> Unit)? = null
)

@Composable
fun NovaMessageDialog(
    state: NovaDialogState,
    onDismiss: () -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    val (icon: ImageVector, tint: Color) = when (state.kind) {
        DialogKind.SUCCESS -> Icons.Rounded.CheckCircle to palette.success
        DialogKind.ERROR -> Icons.Rounded.Error to palette.error
        DialogKind.WARNING -> Icons.Rounded.Warning to palette.warning
        DialogKind.INFO -> Icons.Rounded.Info to palette.info
    }

    Dialog(onDismissRequest = onDismiss) {
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (state.isDestructive) palette.error else tint,
            cornerRadius = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(56.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.message,
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                if (state.onConfirm != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlineNeonButton(
                            text = state.cancelLabel ?: strings.cancel,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        NeonButton(
                            text = state.confirmLabel ?: strings.confirm,
                            onClick = {
                                state.onConfirm.invoke()
                                onDismiss()
                            },
                            accentOverride = if (state.isDestructive) palette.error else palette.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    NeonButton(
                        text = state.confirmLabel ?: strings.ok,
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun UploadProgressDialog(state: UploadProgressState) {
    if (!state.active) return
    val palette = LocalNovaPalette.current
    val progress = if (state.totalFiles > 0) {
        state.uploadedFiles.toFloat() / state.totalFiles.toFloat()
    } else 0f

    Dialog(onDismissRequest = {}) {
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.statusMessage.ifBlank { "Uploading..." },
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.currentFile,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = palette.accent,
                    trackColor = palette.cardSurfaceElevated
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.uploadedFiles} / ${state.totalFiles}",
                        color = palette.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${FormatUtils.formatBytes(state.uploadedBytes)} / ${FormatUtils.formatBytes(state.totalBytes)}",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
