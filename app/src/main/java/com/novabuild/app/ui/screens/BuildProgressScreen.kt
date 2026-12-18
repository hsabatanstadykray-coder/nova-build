package com.novabuild.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.AppStrings
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.StageStatus
import com.novabuild.app.ui.components.CircularProgressRing
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette
import kotlinx.coroutines.delay

@Composable
fun BuildProgressScreen(
    record: BuildRecord?,
    onBack: () -> Unit,
    onRefreshStatus: (String) -> Unit,
    onBuildSucceeded: (BuildRecord) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(record?.id, record?.status) {
        if (record != null && record.status == OperationStatus.IN_PROGRESS) {
            var tick = 0
            while (true) {
                if (tick % 8 == 0) {
                    onRefreshStatus(record.id)
                }
                delay(1000)
                nowMillis = System.currentTimeMillis()
                tick++
            }
        }
    }

    LaunchedEffect(record?.status, record?.id) {
        if (record != null && record.status == OperationStatus.SUCCESS && record.apkDownloadUrl.isNotBlank()) {
            delay(500)
            onBuildSucceeded(record)
        }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.buildingTitle,
                subtitle = record?.projectName,
                showBack = true,
                onBack = onBack,
                trailingAction = {
                    if (record != null && record.status == OperationStatus.IN_PROGRESS) {
                        IconButton(onClick = { onRefreshStatus(record.id) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = strings.refresh, tint = palette.accent)
                        }
                    }
                }
            )

            if (record == null) {
                BoxCenteredMessage(strings.emptyState, strings.backToHome, onBack)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressRing(progressPercent = record.progressPercent)

                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            InfoLine(strings.runNumberLabel, if (record.runNumber > 0) "#${record.runNumber}" else "Queued")
                            InfoLine(strings.repoName, record.repoFullName)
                            InfoLine(strings.branch, record.branch)
                            InfoLine(strings.buildDateLabel, FormatUtils.formatDateTime(record.startedAt))
                            InfoLine(strings.elapsedTime, FormatUtils.formatDuration(record.startedAt, if (record.finishedAt > 0) record.finishedAt else nowMillis))
                            if (record.actionsUrl.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                OutlineNeonButton(
                                    text = strings.openActions,
                                    icon = Icons.Rounded.OpenInBrowser,
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(record.actionsUrl)))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            record.stages.forEach { stage ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (stage.status) {
                                        StageStatus.COMPLETED -> Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.success,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        StageStatus.RUNNING -> CircularProgressIndicator(
                                            color = palette.accent,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        StageStatus.FAILED -> Icon(
                                            Icons.Rounded.Error,
                                            contentDescription = null,
                                            tint = palette.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        StageStatus.SKIPPED -> Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.success.copy(alpha = 0.8f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        StageStatus.PENDING -> Icon(
                                            Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stageTitle(stage.titleKey, strings),
                                        color = when (stage.status) {
                                            StageStatus.COMPLETED -> palette.textPrimary
                                            StageStatus.RUNNING -> palette.accent
                                            StageStatus.FAILED -> palette.error
                                            StageStatus.SKIPPED -> palette.textSecondary
                                            StageStatus.PENDING -> palette.textSecondary
                                        },
                                        fontWeight = if (stage.status == StageStatus.RUNNING) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    if (record.status == OperationStatus.FAILED && record.errorMessage.isNotBlank()) {
                        GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.error) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(record.errorMessage, color = palette.error, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (record.logsExcerpt.isNotBlank()) {
                                    Text(
                                        text = record.logsExcerpt.take(5000),
                                        color = palette.textSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun stageTitle(key: String, strings: AppStrings): String = when (key) {
    "stage_verify" -> strings.stageVerify
    "stage_prepare" -> strings.stagePrepare
    "stage_upload" -> strings.stageUpload
    "stage_env" -> strings.stageEnv
    "stage_deps" -> strings.stageDeps
    "stage_build" -> strings.stageBuild
    "stage_extract" -> strings.stageExtract
    "stage_upload_apk" -> strings.stageUploadApk
    "stage_ready" -> strings.stageReady
    else -> key
}
