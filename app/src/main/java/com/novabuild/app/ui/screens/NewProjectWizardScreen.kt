package com.novabuild.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.novabuild.app.domain.WorkflowGenerator
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.model.ProjectDetectionResult
import com.novabuild.app.model.ProjectSourceType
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

@Composable
fun NewProjectWizardScreen(
    repos: List<GitHubRepo>,
    buildSettings: BuildSettings,
    onBack: () -> Unit,
    onInspectSource: suspend (
        ProjectSourceType,
        Uri?,
        String,
        GitHubRepo?,
        String,
        String
    ) -> ProjectDetectionResult,
    onRequestConfirm: (NovaDialogState) -> Unit,
    onStartOperation: (
        projectName: String,
        description: String,
        sourceType: ProjectSourceType,
        sourceUri: Uri?,
        githubImportUrl: String,
        createNewRepo: Boolean,
        existingRepo: GitHubRepo?,
        newRepoName: String,
        isPrivate: Boolean,
        branch: String,
        projectType: ProjectType,
        workflowYaml: String,
        triggerBuild: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(1) }
    var sourceType by remember { mutableStateOf(ProjectSourceType.FOLDER_SAF) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedLabel by remember { mutableStateOf("") }
    var githubUrl by remember { mutableStateOf("") }
    var selectedExistingRepo by remember { mutableStateOf(repos.firstOrNull()) }

    var createNewRepo by remember { mutableStateOf(true) }
    var projectName by remember { mutableStateOf("") }
    var repoName by remember { mutableStateOf("") }
    var repoDesc by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var branch by remember { mutableStateOf("main") }

    var isInspecting by remember { mutableStateOf(false) }
    var detection by remember { mutableStateOf<ProjectDetectionResult?>(null) }
    var chosenType by remember { mutableStateOf(ProjectType.ANDROID_KOTLIN) }
    var workflowYaml by remember { mutableStateOf("") }
    var createRelease by remember { mutableStateOf(buildSettings.createReleaseByDefault) }
    var triggerBuild by remember { mutableStateOf(true) }
    var showWorkflowEditor by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            pickedUri = uri
            val docName = DocumentFile.fromTreeUri(context, uri)?.name ?: "my-app"
            pickedLabel = docName
            if (projectName.isBlank()) projectName = docName
            if (repoName.isBlank()) repoName = docName.lowercase().replace(Regex("[^a-z0-9-]"), "-")
        }
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedUri = uri
            val docName = DocumentFile.fromSingleUri(context, uri)?.name?.removeSuffix(".zip") ?: "my-app"
            pickedLabel = "$docName.zip"
            if (projectName.isBlank()) projectName = docName
            if (repoName.isBlank()) repoName = docName.lowercase().replace(Regex("[^a-z0-9-]"), "-")
        }
    }

    fun runInspection() {
        scope.launch {
            isInspecting = true
            try {
                val res = onInspectSource(
                    sourceType,
                    pickedUri,
                    githubUrl,
                    selectedExistingRepo,
                    projectName.ifBlank { repoName.ifBlank { "NovaApp" } },
                    branch.ifBlank { "main" }
                )
                detection = res
                chosenType = res.detectedType
                triggerBuild = res.canBuildApk
                workflowYaml = WorkflowGenerator.generateWorkflow(
                    projectName = projectName.ifBlank { repoName.ifBlank { "NovaApp" } },
                    projectType = res.detectedType,
                    branch = branch.ifBlank { "main" },
                    settings = buildSettings,
                    createRelease = createRelease
                )
            } catch (e: Exception) {
                onRequestConfirm(
                    NovaDialogState("Inspection Note", e.message ?: "Could not auto-inspect source", DialogKind.WARNING)
                )
            } finally {
                isInspecting = false
            }
        }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.wizardTitle,
                subtitle = when (step) {
                    1 -> strings.step1Source
                    2 -> strings.step2Repo
                    else -> strings.step3Build
                },
                showBack = true,
                onBack = onBack
            )

            // Step indicator
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1 to strings.step1Source, 2 to strings.step2Repo, 3 to strings.step3Build).forEach { (idx, label) ->
                    val active = step == idx
                    GlowCard(
                        modifier = Modifier.weight(1f),
                        borderColor = if (active) palette.accent else palette.textSecondary.copy(alpha = 0.3f),
                        cornerRadius = 12.dp,
                        onClick = { if (idx < step) step = idx }
                    ) {
                        Text(
                            text = label,
                            color = if (active) palette.accent else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    1 -> {
                        val sources = listOf(
                            Triple(ProjectSourceType.FOLDER_SAF, strings.pickFolder, Icons.Rounded.FolderOpen),
                            Triple(ProjectSourceType.ZIP_FILE, strings.pickZip, Icons.Rounded.Archive),
                            Triple(ProjectSourceType.GITHUB_URL, strings.importGitHubUrl, Icons.Rounded.Link),
                            Triple(ProjectSourceType.EXISTING_REPO, strings.useExistingRepo, Icons.Rounded.Source)
                        )
                        sources.forEach { (type, label, icon) ->
                            val selected = sourceType == type
                            GlowCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (selected) palette.accent else palette.textSecondary.copy(alpha = 0.35f),
                                onClick = {
                                    sourceType = type
                                    when (type) {
                                        ProjectSourceType.FOLDER_SAF -> folderPicker.launch(null)
                                        ProjectSourceType.ZIP_FILE -> zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                                        ProjectSourceType.GITHUB_URL -> createNewRepo = false
                                        ProjectSourceType.EXISTING_REPO -> createNewRepo = false
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = null)
                                    Spacer(Modifier.width(8.dp))
                                    Icon(icon, contentDescription = null, tint = palette.accent)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        if (selected && pickedLabel.isNotBlank() && (type == ProjectSourceType.FOLDER_SAF || type == ProjectSourceType.ZIP_FILE)) {
                                            Text(pickedLabel, color = palette.success, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (sourceType == ProjectSourceType.GITHUB_URL) {
                            OutlinedTextField(
                                value = githubUrl,
                                onValueChange = { githubUrl = it },
                                label = { Text("https://github.com/owner/repo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (sourceType == ProjectSourceType.EXISTING_REPO) {
                            Text(strings.githubRepos, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (repos.isEmpty()) {
                                Text("No loaded repositories. Connect GitHub or refresh Repos first.", color = palette.warning, fontSize = 12.sp)
                            } else {
                                repos.take(15).forEach { r ->
                                    val sel = selectedExistingRepo?.id == r.id
                                    GlowCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        borderColor = if (sel) palette.accent else palette.textSecondary.copy(alpha = 0.25f),
                                        cornerRadius = 12.dp,
                                        onClick = {
                                            selectedExistingRepo = r
                                            projectName = r.name
                                            repoName = r.name
                                            branch = r.defaultBranch
                                        }
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = sel, onClick = null)
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(r.fullName, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Text(r.defaultBranch, color = palette.textSecondary, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (sourceType == ProjectSourceType.FOLDER_SAF || sourceType == ProjectSourceType.ZIP_FILE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = createNewRepo,
                                            onClick = { createNewRepo = true },
                                            label = { Text(strings.createNewRepo) }
                                        )
                                        FilterChip(
                                            selected = !createNewRepo,
                                            onClick = { createNewRepo = false },
                                            label = { Text(strings.useExistingRepo) }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = projectName,
                                    onValueChange = { projectName = it },
                                    label = { Text("Project Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (createNewRepo) {
                                    OutlinedTextField(
                                        value = repoName,
                                        onValueChange = { repoName = it },
                                        label = { Text(strings.repoName) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = repoDesc,
                                        onValueChange = { repoDesc = it },
                                        label = { Text(strings.repoDesc) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                                        Text(if (isPrivate) strings.privateRepo else strings.publicRepo, color = palette.textPrimary)
                                    }
                                } else if (sourceType != ProjectSourceType.GITHUB_URL) {
                                    Text(strings.useExistingRepo, color = palette.textSecondary, fontSize = 12.sp)
                                    repos.take(10).forEach { r ->
                                        val sel = selectedExistingRepo?.id == r.id
                                        GlowCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            borderColor = if (sel) palette.accent else palette.textSecondary.copy(alpha = 0.25f),
                                            cornerRadius = 12.dp,
                                            onClick = {
                                                selectedExistingRepo = r
                                                repoName = r.name
                                                branch = r.defaultBranch
                                            }
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                RadioButton(selected = sel, onClick = null)
                                                Text(r.fullName, color = palette.textPrimary, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = branch,
                                    onValueChange = { branch = it },
                                    label = { Text(strings.branch) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    3 -> {
                        if (isInspecting) {
                            Row(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(color = palette.accent)
                            }
                        }

                        detection?.let { det ->
                            GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.info) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${strings.detectedType}: ${det.detectedType.displayName}", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text("Files: ${det.filesCount} • Size: ${FormatUtils.formatBytes(det.totalBytes)} • ${det.confidenceLabel}", color = palette.textSecondary, fontSize = 12.sp)
                                    if (det.detectedFiles.isNotEmpty()) {
                                        Text("Key files: ${det.detectedFiles.joinToString(", ")}", color = palette.textSecondary, fontSize = 11.sp)
                                    }
                                    det.warnings.forEach { w ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(w, color = palette.warning, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Override Project Type / Build System", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ProjectType.entries) { pt ->
                                        FilterChip(
                                            selected = chosenType == pt,
                                            onClick = {
                                                chosenType = pt
                                                triggerBuild = pt.supportsApkBuild
                                                workflowYaml = WorkflowGenerator.generateWorkflow(
                                                    projectName = projectName.ifBlank { repoName.ifBlank { "NovaApp" } },
                                                    projectType = pt,
                                                    branch = branch.ifBlank { "main" },
                                                    settings = buildSettings,
                                                    createRelease = createRelease
                                                )
                                            },
                                            label = { Text(pt.displayName, fontSize = 12.sp) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (triggerBuild) strings.uploadAndBuild else strings.uploadOnly, color = palette.textPrimary, fontSize = 14.sp)
                                    Switch(
                                        checked = triggerBuild,
                                        onCheckedChange = { triggerBuild = it },
                                        enabled = chosenType.supportsApkBuild
                                    )
                                }

                                if (triggerBuild) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Publish GitHub Release (.apk)", color = palette.textPrimary, fontSize = 13.sp)
                                        Switch(
                                            checked = createRelease,
                                            onCheckedChange = {
                                                createRelease = it
                                                workflowYaml = WorkflowGenerator.generateWorkflow(
                                                    projectName = projectName.ifBlank { repoName.ifBlank { "NovaApp" } },
                                                    projectType = chosenType,
                                                    branch = branch.ifBlank { "main" },
                                                    settings = buildSettings,
                                                    createRelease = it
                                                )
                                            }
                                        )
                                    }
                                    OutlineNeonButton(
                                        text = if (showWorkflowEditor) "Hide Workflow YAML" else "Edit Workflow YAML (.github/workflows/nova-build.yml)",
                                        onClick = { showWorkflowEditor = !showWorkflowEditor },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (showWorkflowEditor) {
                                        OutlinedTextField(
                                            value = workflowYaml,
                                            onValueChange = { workflowYaml = it },
                                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                                            modifier = Modifier.fillMaxWidth().height(220.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Wizard Navigation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step > 1) {
                    OutlineNeonButton(
                        text = strings.previous,
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (step < 3) {
                    NeonButton(
                        text = strings.next,
                        onClick = {
                            if (step == 1) {
                                if ((sourceType == ProjectSourceType.FOLDER_SAF || sourceType == ProjectSourceType.ZIP_FILE) && pickedUri == null) {
                                    onRequestConfirm(NovaDialogState("Select Source", "Please pick a folder or ZIP file first.", DialogKind.WARNING))
                                    return@NeonButton
                                }
                                step = 2
                            } else if (step == 2) {
                                step = 3
                                runInspection()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    NeonButton(
                        text = strings.startProcess,
                        icon = Icons.Rounded.RocketLaunch,
                        onClick = {
                            onRequestConfirm(
                                NovaDialogState(
                                    title = strings.startProcess,
                                    message = if (triggerBuild) {
                                        "Upload project & start GitHub Actions APK build?"
                                    } else {
                                        "Upload project to GitHub without building?"
                                    },
                                    kind = DialogKind.INFO,
                                    confirmLabel = strings.confirm,
                                    onConfirm = {
                                        onStartOperation(
                                            projectName.ifBlank { repoName.ifBlank { "NovaApp" } },
                                            repoDesc,
                                            sourceType,
                                            pickedUri,
                                            githubUrl,
                                            createNewRepo,
                                            selectedExistingRepo,
                                            repoName.ifBlank { projectName.ifBlank { "nova-app" } },
                                            isPrivate,
                                            branch.ifBlank { "main" },
                                            chosenType,
                                            workflowYaml,
                                            triggerBuild
                                        )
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
