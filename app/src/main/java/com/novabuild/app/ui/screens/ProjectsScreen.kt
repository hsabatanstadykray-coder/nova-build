package com.novabuild.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.ProjectItem
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.components.StatusBadge
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun ProjectsScreen(
    projects: List<ProjectItem>,
    onNewProject: () -> Unit,
    onOpenProject: (ProjectItem) -> Unit,
    onBuildProject: (ProjectItem) -> Unit,
    onOpenReleases: (ProjectItem) -> Unit,
    onDeleteProject: (ProjectItem, Boolean) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<ProjectItem?>(null) }

    val filtered = remember(projects, query) {
        if (query.isBlank()) projects
        else projects.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.fullRepoName.contains(query, ignoreCase = true) ||
                it.projectType.displayName.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = strings.myProjects, subtitle = "${projects.size} ${strings.statsProjects}")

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
            Spacer(Modifier.height(10.dp))

            NeonButton(
                text = strings.newProject,
                icon = Icons.Rounded.Add,
                onClick = onNewProject,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.emptyState,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 108.dp)
                ) {
                    items(filtered, key = { it.id }) { proj ->
                        var menuOpen by remember { mutableStateOf(false) }
                        GlowCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenProject(proj) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Android, contentDescription = null, tint = palette.accent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = proj.name,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${proj.projectType.displayName} • ${proj.fullRepoName.ifBlank { "Local" }}",
                                            color = palette.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusBadge(proj.lastBuildStatus)
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = palette.textSecondary)
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            DropdownMenuItem(
                                                text = { Text(strings.buildApk) },
                                                leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                                                onClick = {
                                                    menuOpen = false
                                                    onBuildProject(proj)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.releasesTitle) },
                                                onClick = {
                                                    menuOpen = false
                                                    onOpenReleases(proj)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.delete, color = palette.error) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = palette.error) },
                                                onClick = {
                                                    menuOpen = false
                                                    deleteCandidate = proj
                                                }
                                            )
                                        }
                                    }
                                }
                                if (proj.lastBuildAt > 0L) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "${strings.buildDateLabel}: ${FormatUtils.formatDateTime(proj.lastBuildAt)}",
                                        color = palette.textSecondary,
                                        fontSize = 11.sp
                                    )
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
        var deleteRemote by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { deleteCandidate = null }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.error, cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.delete, color = palette.error, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Remove \"${toDelete.name}\" from Nova Build project list?", color = palette.textPrimary, fontSize = 14.sp)
                    if (toDelete.fullRepoName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = deleteRemote, onCheckedChange = { deleteRemote = it })
                            Text(
                                text = "Also delete GitHub repository (${toDelete.fullRepoName}) permanently",
                                color = palette.error,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { deleteCandidate = null }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.delete,
                            accentOverride = palette.error,
                            onClick = {
                                onDeleteProject(toDelete, deleteRemote)
                                deleteCandidate = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
