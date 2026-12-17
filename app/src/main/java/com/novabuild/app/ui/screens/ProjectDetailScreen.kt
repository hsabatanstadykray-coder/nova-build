package com.novabuild.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.ProjectItem
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun ProjectDetailScreen(
    project: ProjectItem,
    projectRecords: List<BuildRecord>,
    onBack: () -> Unit,
    onUpdateProject: (ProjectItem) -> Unit,
    onBuildApk: (ProjectItem) -> Unit,
    onBrowseRepo: (ProjectItem) -> Unit,
    onOpenReleases: (ProjectItem) -> Unit,
    onOpenRecord: (BuildRecord) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var editName by remember(project.id) { mutableStateOf(project.name) }
    var editBranch by remember(project.id) { mutableStateOf(project.branch) }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = project.name,
                subtitle = project.projectType.displayName,
                showBack = true,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoLine("Repository", project.fullRepoName.ifBlank { "Local" })
                            InfoLine(strings.branch, project.branch)
                            InfoLine(strings.detectedType, project.projectType.displayName)
                            if (project.lastApkSizeBytes > 0L) {
                                InfoLine(strings.fileSizeLabel, FormatUtils.formatBytes(project.lastApkSizeBytes))
                            }
                            Spacer(Modifier.height(4.dp))
                            NeonButton(
                                text = strings.buildApk,
                                icon = Icons.Rounded.Build,
                                onClick = { onBuildApk(project) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlineNeonButton(
                                    text = strings.githubRepos,
                                    icon = Icons.Rounded.Folder,
                                    onClick = { onBrowseRepo(project) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlineNeonButton(
                                    text = strings.releasesTitle,
                                    icon = Icons.Rounded.NewReleases,
                                    onClick = { onOpenReleases(project) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Edit Project Settings", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text("Project Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = editBranch,
                                onValueChange = { editBranch = it },
                                label = { Text(strings.branch) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlineNeonButton(
                                text = strings.save,
                                icon = Icons.Rounded.Save,
                                onClick = {
                                    onUpdateProject(project.copy(name = editName.trim(), branch = editBranch.trim()))
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    Text(strings.buildHistory, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                if (projectRecords.isEmpty()) {
                    item {
                        Text(strings.noRecentOperations, color = palette.textSecondary, fontSize = 12.sp)
                    }
                } else {
                    items(projectRecords, key = { it.id }) { rec ->
                        OperationSummaryRow(rec, onClick = { onOpenRecord(rec) })
                    }
                }
            }
        }
    }
}
