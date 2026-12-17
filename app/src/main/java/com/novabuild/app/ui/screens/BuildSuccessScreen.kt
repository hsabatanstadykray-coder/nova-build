package com.novabuild.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.domain.DownloadHelper
import com.novabuild.app.domain.DownloadedApkResult
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.ui.components.ConfettiBurst
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaDialogState
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun BuildSuccessScreen(
    record: BuildRecord,
    downloadProgress: Int?,
    downloadedApk: DownloadedApkResult?,
    onBack: () -> Unit,
    onDownloadApk: (BuildRecord) -> Unit,
    onViewDetails: (BuildRecord) -> Unit,
    onRebuild: (BuildRecord) -> Unit,
    onBackToHome: () -> Unit,
    onShowDialog: (NovaDialogState) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    val shareableUrl = if (record.releaseUrl.isNotBlank() && record.apkDownloadUrl.contains("/releases/download/")) {
        record.apkDownloadUrl
    } else {
        record.releaseUrl.ifBlank { record.actionsUrl.ifBlank { record.apkDownloadUrl } }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(title = strings.buildSuccessTitle, showBack = true, onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ConfettiBurst()
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.success,
                        modifier = Modifier.size(86.dp)
                    )
                }

                Text(
                    text = strings.buildSuccessTitle,
                    color = palette.success,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = strings.buildSuccessSubtitle,
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.success) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Android, contentDescription = null, tint = palette.success, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.size(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.projectName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(record.apkFileName.ifBlank { "${record.projectName}.apk" }, color = palette.accent, fontSize = 12.sp)
                            }
                        }
                        InfoLine(strings.versionLabel, record.apkVersion.ifBlank { "v1.0.${record.runNumber}" })
                        InfoLine(strings.fileSizeLabel, FormatUtils.formatBytes(record.apkSizeBytes))
                        InfoLine(strings.buildDateLabel, FormatUtils.formatDateTime(record.finishedAt.takeIf { it > 0 } ?: record.startedAt))
                        InfoLine(strings.runNumberLabel, "#${record.runNumber}")
                        InfoLine(strings.sourceLabel, record.apkSourceLabel.ifBlank { "GitHub Actions" })
                    }
                }

                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(strings.directLinkLabel, color = palette.textSecondary, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = shareableUrl,
                                color = palette.info,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Nova Build APK", shareableUrl))
                                onShowDialog(NovaDialogState(strings.linkCopied, shareableUrl, DialogKind.SUCCESS))
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyLink, tint = palette.accent)
                            }
                        }
                    }
                }

                if (downloadProgress != null) {
                    LinearProgressIndicator(
                        progress = { downloadProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = palette.accent
                    )
                    Text("${strings.loading} $downloadProgress%", color = palette.accent, fontSize = 12.sp)
                }

                // 1. Download APK Now
                NeonButton(
                    text = strings.downloadApkNow,
                    icon = Icons.Rounded.Download,
                    enabled = downloadProgress == null,
                    onClick = { onDownloadApk(record) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (downloadedApk != null) {
                    NeonButton(
                        text = strings.installApk,
                        icon = Icons.Rounded.InstallMobile,
                        accentOverride = palette.success,
                        onClick = { DownloadHelper.launchApkInstaller(context, downloadedApk.installUri) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Copy & 3. Share
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = strings.copyLink,
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Nova Build APK", shareableUrl))
                            onShowDialog(NovaDialogState(strings.linkCopied, shareableUrl, DialogKind.SUCCESS))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = strings.shareLink,
                        icon = Icons.Rounded.Share,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${record.projectName} APK:\n$shareableUrl")
                            }
                            context.startActivity(Intent.createChooser(intent, strings.shareLink))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 4. Open GitHub Release & 5. View Details
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = strings.openReleasePage,
                        icon = Icons.Rounded.OpenInBrowser,
                        onClick = {
                            val target = record.releaseUrl.ifBlank { record.actionsUrl }
                            if (target.isNotBlank()) {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = strings.viewBuildDetails,
                        icon = Icons.Rounded.Info,
                        onClick = { onViewDetails(record) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 6. Rebuild & 7. Back to Home
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = strings.rebuild,
                        icon = Icons.Rounded.Refresh,
                        onClick = { onRebuild(record) },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = strings.backToHome,
                        icon = Icons.Rounded.Home,
                        onClick = onBackToHome,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
