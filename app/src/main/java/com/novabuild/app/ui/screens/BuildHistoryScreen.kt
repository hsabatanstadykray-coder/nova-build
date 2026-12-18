package com.novabuild.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.components.StatusBadge
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun BuildHistoryScreen(
    records: List<BuildRecord>,
    onBack: () -> Unit,
    onOpenRecord: (BuildRecord) -> Unit,
    onDownloadApk: (BuildRecord) -> Unit,
    onDeleteRecord: (BuildRecord, Boolean, Boolean) -> Unit,
    onClearHistory: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<OperationStatus?>(null) }
    var typeFilter by remember { mutableStateOf<OperationType?>(null) }
    var daysFilter by remember { mutableStateOf<Int?>(null) }
    var deleteCandidate by remember { mutableStateOf<BuildRecord?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var deleteRemoteRun by remember { mutableStateOf(true) }
    var deleteRemoteRelease by remember { mutableStateOf(true) }
    var clearRemoteRuns by remember { mutableStateOf(false) }
    var clearRemoteReleases by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val filtered = remember(records, query, statusFilter, typeFilter, daysFilter) {
        records.filter { rec ->
            val matchQuery = query.isBlank() ||
                rec.projectName.contains(query, ignoreCase = true) ||
                rec.repoFullName.contains(query, ignoreCase = true) ||
                rec.netlifyUrl.contains(query, ignoreCase = true)
            val matchStatus = statusFilter == null || rec.status == statusFilter
            val matchType = typeFilter == null || rec.operationType == typeFilter
            val matchDate = daysFilter == null || (now - rec.startedAt) <= daysFilter!! * 86_400_000L
            matchQuery && matchStatus && matchType && matchDate
        }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.buildHistory,
                showBack = true,
                onBack = onBack,
                trailingAction = {
                    if (records.isNotEmpty()) {
                        IconButton(onClick = {
                            clearRemoteRuns = false
                            clearRemoteReleases = false
                            showClearDialog = true
                        }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = strings.clearHistory, tint = palette.error)
                        }
                    }
                }
            )

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchHint, color = palette.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.accent.copy(alpha = 0.4f),
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text(strings.filterAll) })
                    }
                    item {
                        FilterChip(selected = statusFilter == OperationStatus.SUCCESS, onClick = { statusFilter = OperationStatus.SUCCESS }, label = { Text(strings.filterSuccess) })
                    }
                    item {
                        FilterChip(selected = statusFilter == OperationStatus.FAILED, onClick = { statusFilter = OperationStatus.FAILED }, label = { Text(strings.filterFailed) })
                    }
                    item {
                        FilterChip(selected = statusFilter == OperationStatus.IN_PROGRESS, onClick = { statusFilter = OperationStatus.IN_PROGRESS }, label = { Text(strings.filterInProgress) })
                    }
                    item {
                        FilterChip(selected = daysFilter == 1, onClick = { daysFilter = if (daysFilter == 1) null else 1 }, label = { Text("24h") })
                    }
                    item {
                        FilterChip(selected = daysFilter == 7, onClick = { daysFilter = if (daysFilter == 7) null else 7 }, label = { Text("7d") })
                    }
                    item {
                        FilterChip(
                            selected = typeFilter == OperationType.NETLIFY_DEPLOY,
                            onClick = { typeFilter = if (typeFilter == OperationType.NETLIFY_DEPLOY) null else OperationType.NETLIFY_DEPLOY },
                            label = { Text("Netlify") }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            GlowCard(modifier = Modifier.fillMaxWidth()) {
                                Text(strings.emptyState, color = palette.textSecondary, modifier = Modifier.padding(18.dp))
                            }
                        }
                    }
                    items(filtered, key = { it.id }) { rec ->
                        GlowCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRecord(rec) }) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (rec.runNumber > 0) "${rec.projectName} #${rec.runNumber}" else rec.projectName,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "${rec.operationType.key} • ${rec.projectType.displayName}",
                                            color = palette.accent,
                                            fontSize = 11.sp
                                        )
                                    }
                                    StatusBadge(rec.status)
                                    IconButton(onClick = {
                                        deleteRemoteRun = rec.runId > 0L
                                        deleteRemoteRelease = releaseTagOf(rec).isNotBlank()
                                        deleteCandidate = rec
                                    }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = strings.delete, tint = palette.error)
                                    }
                                }
                                Text(FormatUtils.formatDateTime(rec.startedAt), color = palette.textSecondary, fontSize = 11.sp)
                                if (rec.errorMessage.isNotBlank()) {
                                    Text(rec.errorMessage, color = palette.error, fontSize = 12.sp, maxLines = 2)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (rec.actionsUrl.isNotBlank() || rec.netlifyUrl.isNotBlank()) {
                                        OutlineNeonButton(
                                            text = if (rec.netlifyUrl.isNotBlank()) strings.openSite else strings.openActions,
                                            icon = Icons.Rounded.OpenInBrowser,
                                            onClick = {
                                                val target = rec.netlifyUrl.ifBlank { rec.actionsUrl }
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rec.apkDownloadUrl.isNotBlank()) {
                                        OutlineNeonButton(
                                            text = strings.downloadApkNow,
                                            icon = Icons.Rounded.Download,
                                            onClick = { onDownloadApk(rec) },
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
    }

    val toDelete = deleteCandidate
    if (toDelete != null) {
        val tag = releaseTagOf(toDelete)
        Dialog(onDismissRequest = { deleteCandidate = null }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.error, cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("حذف عملية البناء", color = palette.error, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "${toDelete.projectName}${if (toDelete.runNumber > 0) " #${toDelete.runNumber}" else ""}",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("سيتم حذف العملية من السجل المحلي للتطبيق.", color = palette.textSecondary, fontSize = 12.sp)
                    if (toDelete.runId > 0L && toDelete.repoFullName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = deleteRemoteRun, onCheckedChange = { deleteRemoteRun = it })
                            Text(
                                "حذف Workflow Run من GitHub أيضاً (مع Artifacts والسجلات)",
                                color = palette.error,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (tag.isNotBlank() && toDelete.repoFullName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = deleteRemoteRelease, onCheckedChange = { deleteRemoteRelease = it })
                            Text(
                                "حذف GitHub Release والوسم ($tag) وملف APK أيضاً",
                                color = palette.error,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if ((deleteRemoteRun && toDelete.runId > 0L) || (deleteRemoteRelease && tag.isNotBlank())) {
                        Text(
                            "الحذف من GitHub نهائي ولا يمكن التراجع عنه.",
                            color = palette.warning,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { deleteCandidate = null }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.delete,
                            accentOverride = palette.error,
                            onClick = {
                                val rec = toDelete
                                val runFlag = deleteRemoteRun && rec.runId > 0L && rec.repoFullName.isNotBlank()
                                val relFlag = deleteRemoteRelease && releaseTagOf(rec).isNotBlank() && rec.repoFullName.isNotBlank()
                                deleteCandidate = null
                                onDeleteRecord(rec, runFlag, relFlag)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        Dialog(onDismissRequest = { showClearDialog = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.error, cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.clearHistory, color = palette.error, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(strings.clearHistoryConfirm, color = palette.textPrimary, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearRemoteRuns, onCheckedChange = { clearRemoteRuns = it })
                        Text(
                            "حذف جميع Workflow Runs من GitHub أيضاً",
                            color = palette.error,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearRemoteReleases, onCheckedChange = { clearRemoteReleases = it })
                        Text(
                            "حذف جميع GitHub Releases والوسوم وملفات APK أيضاً",
                            color = palette.error,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (clearRemoteRuns || clearRemoteReleases) {
                        Text(
                            "سيتم حذف العمليات المرتبطة من GitHub نهائياً ولا يمكن التراجع عنها.",
                            color = palette.warning,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showClearDialog = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.delete,
                            accentOverride = palette.error,
                            onClick = {
                                val runs = clearRemoteRuns
                                val releases = clearRemoteReleases
                                showClearDialog = false
                                onClearHistory(runs, releases)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}


private fun releaseTagOf(record: BuildRecord): String {
    if (record.apkVersion.isNotBlank()) return record.apkVersion.trim()
    val match = Regex("/tag/([^/?#]+)").find(record.releaseUrl)
    return match?.groupValues?.getOrNull(1).orEmpty()
}
