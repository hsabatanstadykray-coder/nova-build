package com.novabuild.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.GitHubBranch
import com.novabuild.app.model.GitHubContentItem
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette
import kotlinx.coroutines.launch

@Composable
fun RepoBrowserScreen(
    repo: GitHubRepo,
    branches: List<GitHubBranch>,
    contents: List<GitHubContentItem>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onLoadPath: (branch: String, path: String) -> Unit,
    onCreateBranch: (newBranch: String, fromSha: String) -> Unit,
    onUploadFiles: (branch: String, path: String, uris: List<Uri>) -> Unit,
    onCreateFolder: (branch: String, path: String, folderName: String) -> Unit,
    onDeleteFile: (branch: String, path: String, item: GitHubContentItem) -> Unit,
    onReadFile: suspend (path: String, branch: String) -> Pair<String, String>,
    onSaveFile: (branch: String, path: String, text: String, sha: String?) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var currentBranch by remember(repo.fullName) { mutableStateOf(repo.defaultBranch) }
    var currentPath by remember(repo.fullName) { mutableStateOf("") }
    var showNewBranchDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var editingFilePath by remember { mutableStateOf<String?>(null) }
    var editingText by remember { mutableStateOf("") }
    var editingSha by remember { mutableStateOf<String?>(null) }

    val multiFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            onUploadFiles(currentBranch, currentPath, uris)
        }
    }

    LaunchedEffect(repo.fullName, currentBranch, currentPath) {
        onLoadPath(currentBranch, currentPath)
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = repo.name,
                subtitle = "$currentBranch/${currentPath}",
                showBack = true,
                onBack = {
                    if (currentPath.isNotBlank()) {
                        currentPath = currentPath.substringBeforeLast('/', "")
                    } else {
                        onBack()
                    }
                }
            )

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                // Branch selector row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(branches, key = { it.name }) { br ->
                        FilterChip(
                            selected = br.name == currentBranch,
                            onClick = {
                                currentBranch = br.name
                                currentPath = ""
                            },
                            label = { Text(br.name, fontSize = 12.sp) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showNewBranchDialog = true },
                            label = { Text("+ ${strings.newBranch}", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlineNeonButton(
                        text = strings.uploadFiles,
                        icon = Icons.Rounded.UploadFile,
                        onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = strings.createFolder,
                        icon = Icons.Rounded.CreateNewFolder,
                        onClick = { showNewFolderDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isLoading) {
                    Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(24.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(contents, key = { it.path }) { item ->
                        GlowCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            onClick = {
                                if (item.type == "dir") {
                                    currentPath = item.path
                                } else if (item.size < 300_000) {
                                    scope.launch {
                                        try {
                                            val (text, sha) = onReadFile(item.path, currentBranch)
                                            editingText = text
                                            editingSha = sha
                                            editingFilePath = item.path
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (item.type == "dir") Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (item.type == "dir") palette.accent else palette.info
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    if (item.type != "dir") {
                                        Text(FormatUtils.formatBytes(item.size), color = palette.textSecondary, fontSize = 11.sp)
                                    }
                                }
                                if (item.type != "dir") {
                                    IconButton(onClick = { onDeleteFile(currentBranch, currentPath, item) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = strings.deleteFile, tint = palette.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewBranchDialog) {
        var newBranchName by remember { mutableStateOf("") }
        val baseSha = branches.firstOrNull { it.name == currentBranch }?.commitSha ?: branches.firstOrNull()?.commitSha.orEmpty()
        Dialog(onDismissRequest = { showNewBranchDialog = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.newBranch, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = newBranchName,
                        onValueChange = { newBranchName = it },
                        label = { Text(strings.branch) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showNewBranchDialog = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.confirm,
                            enabled = newBranchName.isNotBlank() && baseSha.isNotBlank(),
                            onClick = {
                                onCreateBranch(newBranchName, baseSha)
                                showNewBranchDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showNewFolderDialog = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.createFolder, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showNewFolderDialog = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.confirm,
                            enabled = folderName.isNotBlank(),
                            onClick = {
                                onCreateFolder(currentBranch, currentPath, folderName)
                                showNewFolderDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    val activeEditPath = editingFilePath
    if (activeEditPath != null) {
        Dialog(onDismissRequest = { editingFilePath = null }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(activeEditPath, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = editingText,
                        onValueChange = { editingText = it },
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        modifier = Modifier.fillMaxWidth().height(280.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.close, onClick = { editingFilePath = null }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.save,
                            icon = Icons.Rounded.Save,
                            onClick = {
                                onSaveFile(currentBranch, activeEditPath, editingText, editingSha)
                                editingFilePath = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
