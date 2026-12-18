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
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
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
    onDeleteRecord: (String) -> Unit,
    onClearHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<OperationStatus?>(null) }
    var typeFilter by remember { mutableStateOf<OperationType?>(null) }
    var daysFilter by remember { mutableStateOf<Int?>(null) }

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
                        IconButton(onClick = onClearHistory) {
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
                                    IconButton(onClick = { onDeleteRecord(rec.id) }) {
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
}
