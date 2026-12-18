package com.novabuild.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.GitHubRelease
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.model.ProjectType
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
fun ReleasesScreen(
    repo: GitHubRepo,
    releases: List<GitHubRelease>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateRelease: (tag: String, title: String, notes: String, apkUri: Uri?) -> Unit,
    onDeleteRelease: (GitHubRelease) -> Unit,
    onDownloadAsset: (BuildRecord) -> Unit,
    onRequestConfirm: (NovaDialogState) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    var showCreate by remember { mutableStateOf(false) }

    LaunchedEffect(repo.fullName) { onRefresh() }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.releasesTitle,
                subtitle = repo.fullName,
                showBack = true,
                onBack = onBack,
                trailingAction = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = strings.refresh, tint = palette.accent)
                    }
                }
            )

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                NeonButton(
                    text = strings.createRelease,
                    icon = Icons.Rounded.Add,
                    onClick = { showCreate = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                if (isLoading) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(26.dp))
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(releases, key = { it.id }) { rel ->
                        val apkAsset = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: rel.assets.firstOrNull()
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rel.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("${rel.tagName} • ${rel.createdAt.take(10)}", color = palette.accent, fontSize = 12.sp)
                                    }
                                    IconButton(onClick = {
                                        onRequestConfirm(
                                            NovaDialogState(
                                                title = strings.delete,
                                                message = "حذف الإصدار ${rel.tagName} والوسم (Tag) من GitHub نهائياً؟",
                                                kind = DialogKind.WARNING,
                                                isDestructive = true,
                                                confirmLabel = strings.delete,
                                                cancelLabel = strings.cancel,
                                                onConfirm = { onDeleteRelease(rel) }
                                            )
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = palette.error)
                                    }
                                }
                                if (rel.body.isNotBlank()) {
                                    Text(rel.body, color = palette.textSecondary, fontSize = 12.sp, maxLines = 3)
                                }
                                if (apkAsset != null) {
                                    Text(
                                        text = "${apkAsset.name} (${FormatUtils.formatBytes(apkAsset.size)})",
                                        color = palette.success,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (apkAsset != null) {
                                        OutlineNeonButton(
                                            text = strings.downloadApkNow,
                                            icon = Icons.Rounded.Download,
                                            onClick = {
                                                onDownloadAsset(
                                                    BuildRecord(
                                                        id = "rel_${rel.id}",
                                                        projectId = "",
                                                        projectName = repo.name,
                                                        projectType = ProjectType.ANDROID_KOTLIN,
                                                        operationType = OperationType.RELEASE,
                                                        status = OperationStatus.SUCCESS,
                                                        repoFullName = repo.fullName,
                                                        releaseUrl = rel.htmlUrl,
                                                        apkDownloadUrl = apkAsset.browserDownloadUrl,
                                                        apkApiDownloadUrl = apkAsset.apiUrl,
                                                        apkFileName = apkAsset.name,
                                                        apkSizeBytes = apkAsset.size,
                                                        apkVersion = rel.tagName,
                                                        apkSourceLabel = "GitHub Release",
                                                        isPrivateRepo = repo.isPrivate
                                                    )
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlineNeonButton(
                                        text = strings.shareLink,
                                        icon = Icons.Rounded.Share,
                                        onClick = {
                                            val url = apkAsset?.browserDownloadUrl ?: rel.htmlUrl
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, url)
                                            }
                                            context.startActivity(Intent.createChooser(intent, strings.shareLink))
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var tag by remember { mutableStateOf("v1.0.0") }
        var title by remember { mutableStateOf("${repo.name} v1.0.0") }
        var notes by remember { mutableStateOf("") }
        var apkUri by remember { mutableStateOf<Uri?>(null) }
        val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            apkUri = uri
        }
        Dialog(onDismissRequest = { showCreate = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.createRelease, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text(strings.tagVersion) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.releaseTitle) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(strings.releaseNotes) }, modifier = Modifier.fillMaxWidth())
                    OutlineNeonButton(
                        text = if (apkUri != null) "APK Attached" else "Attach APK (Optional)",
                        icon = Icons.Rounded.AttachFile,
                        onClick = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showCreate = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.confirm,
                            enabled = tag.isNotBlank() && title.isNotBlank(),
                            onClick = {
                                onCreateRelease(tag, title, notes, apkUri)
                                showCreate = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
