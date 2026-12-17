package com.novabuild.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.novabuild.app.domain.ProjectDetector
import com.novabuild.app.domain.WorkflowGenerator
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.GitHubRepo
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
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private enum class ActiveTool {
    MENU, FILE_EXPLORER, JSON_VIEWER, TEXT_EDITOR, WORKFLOW_YAML, BUILD_LOGS, INSPECTOR, GRADLE_CHECK, FLUTTER_CHECK
}

@Composable
fun ToolsScreen(
    buildSettings: BuildSettings,
    records: List<BuildRecord>,
    repos: List<GitHubRepo>,
    onBack: () -> Unit,
    onOpenReleases: () -> Unit,
    onOpenRepos: () -> Unit,
    onPushWorkflowToRepo: (GitHubRepo, String) -> Unit,
    onShowDialog: (NovaDialogState) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var activeTool by remember { mutableStateOf(ActiveTool.MENU) }

    // Shared tool states
    var explorerFiles by remember { mutableStateOf<List<Pair<String, Uri>>>(emptyList()) }
    var jsonInput by remember { mutableStateOf("{\n  \"app\": \"Nova Build\",\n  \"version\": \"1.0.0\"\n}") }
    var jsonFormatted by remember { mutableStateOf("") }
    var editorText by remember { mutableStateOf("") }
    var editorUri by remember { mutableStateOf<Uri?>(null) }
    var editorFileName by remember { mutableStateOf("untitled.txt") }

    var yamlType by remember { mutableStateOf(ProjectType.ANDROID_KOTLIN) }
    var yamlText by remember {
        mutableStateOf(WorkflowGenerator.generateWorkflow("NovaApp", ProjectType.ANDROID_KOTLIN, "main", buildSettings))
    }
    var selectedTargetRepo by remember { mutableStateOf(repos.firstOrNull()) }

    var inspectReport by remember { mutableStateOf("") }
    var gradleReport by remember { mutableStateOf("") }
    var flutterReport by remember { mutableStateOf("") }

    val explorerFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val root = DocumentFile.fromTreeUri(context, uri)
            val list = root?.listFiles()?.mapNotNull { doc ->
                val name = doc.name ?: return@mapNotNull null
                (if (doc.isDirectory) "📁 $name" else "📄 $name") to doc.uri
            } ?: emptyList()
            explorerFiles = list
        }
    }

    val openTextPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            val name = DocumentFile.fromSingleUri(context, uri)?.name ?: "file.txt"
            when (activeTool) {
                ActiveTool.JSON_VIEWER -> jsonInput = text
                ActiveTool.TEXT_EDITOR -> {
                    editorUri = uri
                    editorFileName = name
                    editorText = text
                }
                ActiveTool.GRADLE_CHECK -> gradleReport = ProjectDetector.analyzeGradleText(text)
                ActiveTool.FLUTTER_CHECK -> flutterReport = ProjectDetector.analyzePubspecText(text)
                else -> Unit
            }
        }
    }

    val saveTextAsPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(editorText.toByteArray(Charsets.UTF_8)) }
            editorUri = uri
            onShowDialog(NovaDialogState("Saved", editorFileName, DialogKind.SUCCESS))
        }
    }

    val inspectFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = ProjectDetector.inspectSafFolder(context, uri, "InspectedProject", "main", buildSettings)
                inspectReport = buildString {
                    appendLine("Detected: ${res.detectedType.displayName}")
                    appendLine("Confidence: ${res.confidenceLabel}")
                    appendLine("Files: ${res.filesCount} (${FormatUtils.formatBytes(res.totalBytes)})")
                    appendLine("Skipped Secrets: ${res.skippedSensitiveCount}")
                    appendLine("Skipped Artifacts: ${res.skippedBuildArtifactsCount}")
                    appendLine("Can Build APK: ${res.canBuildApk}")
                    if (res.detectedFiles.isNotEmpty()) appendLine("Key Files: ${res.detectedFiles.joinToString(", ")}")
                    if (res.warnings.isNotEmpty()) {
                        appendLine("Warnings:")
                        res.warnings.forEach { appendLine("• $it") }
                    }
                }
                if (res.gradleSummary.isNotBlank()) gradleReport = res.gradleSummary
                if (res.flutterSummary.isNotBlank()) flutterReport = res.flutterSummary
            }
        }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.extraTools,
                subtitle = if (activeTool == ActiveTool.MENU) "Developer Utilities" else activeTool.name.replace('_', ' '),
                showBack = true,
                onBack = {
                    if (activeTool != ActiveTool.MENU) activeTool = ActiveTool.MENU else onBack()
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeTool) {
                    ActiveTool.MENU -> {
                        val toolCards = listOf(
                            Triple("مستكشف ملفات المشروع / File Explorer", Icons.Rounded.FolderOpen) { activeTool = ActiveTool.FILE_EXPLORER },
                            Triple("عارض ومُنسق JSON / JSON Viewer", Icons.Rounded.DataObject) { activeTool = ActiveTool.JSON_VIEWER },
                            Triple("محرر النصوص والأكواد / Text Editor", Icons.Rounded.EditNote) { activeTool = ActiveTool.TEXT_EDITOR },
                            Triple("مولد ومحرر Workflow YAML", Icons.Rounded.Code) { activeTool = ActiveTool.WORKFLOW_YAML },
                            Triple("عارض سجلات البناء / Build Logs", Icons.Rounded.ReceiptLong) { activeTool = ActiveTool.BUILD_LOGS },
                            Triple("فاحص ملفات المشروع / Project Inspector", Icons.Rounded.FindInPage) { activeTool = ActiveTool.INSPECTOR },
                            Triple("فاحص إعدادات Gradle", Icons.Rounded.Build) { activeTool = ActiveTool.GRADLE_CHECK },
                            Triple("فاحص إعدادات Flutter", Icons.Rounded.FlutterDash) { activeTool = ActiveTool.FLUTTER_CHECK },
                            Triple("مدير إصدارات APK / Releases", Icons.Rounded.NewReleases, onOpenReleases),
                            Triple("إدارة ملفات المستودعات / GitHub Repos", Icons.Rounded.FolderOpen, onOpenRepos)
                        )
                        items(toolCards) { (title, icon, action) ->
                            GlowCard(modifier = Modifier.fillMaxWidth(), onClick = action) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, contentDescription = null, tint = palette.accent)
                                    Spacer(Modifier.width(12.dp))
                                    Text(title, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                        }
                    }

                    ActiveTool.FILE_EXPLORER -> {
                        item {
                            NeonButton(
                                text = strings.pickFolder,
                                icon = Icons.Rounded.FolderOpen,
                                onClick = { explorerFolderPicker.launch(null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(explorerFiles) { (label, uri) ->
                            GlowCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                onClick = {
                                    if (label.startsWith("📄")) {
                                        val txt = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                                        editorUri = uri
                                        editorFileName = label.removePrefix("📄 ")
                                        editorText = txt
                                        activeTool = ActiveTool.TEXT_EDITOR
                                    }
                                }
                            ) {
                                Text(label, color = palette.textPrimary, modifier = Modifier.padding(14.dp), fontSize = 13.sp)
                            }
                        }
                    }

                    ActiveTool.JSON_VIEWER -> {
                        item {
                            OutlineNeonButton(
                                text = "Load JSON File",
                                onClick = { openTextPicker.launch(arrayOf("application/json", "text/*", "*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = jsonInput,
                                onValueChange = { jsonInput = it },
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                modifier = Modifier.fillMaxWidth().height(180.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            NeonButton(
                                text = "Format & Validate JSON",
                                onClick = {
                                    jsonFormatted = try {
                                        val trimmed = jsonInput.trim()
                                        if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                                        else JSONObject(trimmed).toString(2)
                                    } catch (e: Exception) {
                                        "Invalid JSON: ${e.message}"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (jsonFormatted.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = jsonFormatted,
                                        color = palette.success,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    ActiveTool.TEXT_EDITOR -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlineNeonButton(
                                    text = "Open File",
                                    onClick = { openTextPicker.launch(arrayOf("text/*", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                )
                                NeonButton(
                                    text = strings.save,
                                    icon = Icons.Rounded.Save,
                                    onClick = {
                                        val u = editorUri
                                        if (u != null) {
                                            try {
                                                context.contentResolver.openOutputStream(u, "wt")?.use {
                                                    it.write(editorText.toByteArray(Charsets.UTF_8))
                                                }
                                                onShowDialog(NovaDialogState("Saved", editorFileName, DialogKind.SUCCESS))
                                            } catch (_: Exception) {
                                                saveTextAsPicker.launch(editorFileName)
                                            }
                                        } else {
                                            saveTextAsPicker.launch(editorFileName)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(editorFileName, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = editorText,
                                onValueChange = { editorText = it },
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                                modifier = Modifier.fillMaxWidth().height(360.dp)
                            )
                        }
                    }

                    ActiveTool.WORKFLOW_YAML -> {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ProjectType.entries.filter { it.supportsApkBuild }) { pt ->
                                    FilterChip(
                                        selected = yamlType == pt,
                                        onClick = {
                                            yamlType = pt
                                            yamlText = WorkflowGenerator.generateWorkflow("NovaApp", pt, "main", buildSettings)
                                        },
                                        label = { Text(pt.displayName, fontSize = 12.sp) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = yamlText,
                                onValueChange = { yamlText = it },
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                modifier = Modifier.fillMaxWidth().height(280.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlineNeonButton(
                                    text = strings.copyLink,
                                    icon = Icons.Rounded.ContentCopy,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("nova-build.yml", yamlText))
                                        onShowDialog(NovaDialogState("Copied", "Workflow YAML copied", DialogKind.SUCCESS))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (selectedTargetRepo != null) {
                                    NeonButton(
                                        text = "Push to ${selectedTargetRepo?.name}",
                                        onClick = { selectedTargetRepo?.let { onPushWorkflowToRepo(it, yamlText) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    ActiveTool.BUILD_LOGS -> {
                        val logged = records.filter { it.logsExcerpt.isNotBlank() || it.errorMessage.isNotBlank() }
                        if (logged.isEmpty()) {
                            item {
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("No build logs recorded yet. Run a GitHub Actions build first.", color = palette.textSecondary, modifier = Modifier.padding(16.dp))
                                }
                            }
                        } else {
                            items(logged, key = { it.id }) { rec ->
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${rec.projectName} #${rec.runNumber}", color = palette.accent, fontWeight = FontWeight.Bold)
                                        if (rec.errorMessage.isNotBlank()) Text(rec.errorMessage, color = palette.error, fontSize = 12.sp)
                                        if (rec.logsExcerpt.isNotBlank()) {
                                            Text(rec.logsExcerpt, color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ActiveTool.INSPECTOR -> {
                        item {
                            NeonButton(
                                text = strings.pickFolder,
                                icon = Icons.Rounded.FindInPage,
                                onClick = { inspectFolderPicker.launch(null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (inspectReport.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(inspectReport, color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                                }
                            }
                        }
                    }

                    ActiveTool.GRADLE_CHECK -> {
                        item {
                            NeonButton(
                                text = "Select build.gradle / build.gradle.kts",
                                onClick = { openTextPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (gradleReport.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(gradleReport, color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                                }
                            }
                        }
                    }

                    ActiveTool.FLUTTER_CHECK -> {
                        item {
                            NeonButton(
                                text = "Select pubspec.yaml",
                                onClick = { openTextPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (flutterReport.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                GlowCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(flutterReport, color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
