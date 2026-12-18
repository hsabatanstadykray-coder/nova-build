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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun GitHubReposScreen(
    repos: List<GitHubRepo>,
    isLoading: Boolean,
    isConnected: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateRepo: (String, String, Boolean) -> Unit,
    onSelectRepo: (GitHubRepo) -> Unit,
    onOpenReleases: (GitHubRepo) -> Unit,
    onOpenConnectGitHub: () -> Unit,
    onDeleteRepo: (GitHubRepo) -> Unit = {}
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<GitHubRepo?>(null) }

    LaunchedEffect(isConnected) {
        if (isConnected && repos.isEmpty()) onRefresh()
    }

    val filtered = remember(repos, query) {
        if (query.isBlank()) repos
        else repos.filter {
            it.name.contains(query, ignoreCase = true) || it.description.contains(query, ignoreCase = true)
        }
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(
                title = strings.githubRepos,
                showBack = true,
                onBack = onBack,
                trailingAction = {
                    if (isConnected) {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = strings.refresh, tint = palette.accent)
                        }
                    }
                }
            )

            if (!isConnected) {
                BoxCenteredMessage(
                    message = strings.githubConnectDesc,
                    actionLabel = strings.connectGitHub,
                    onAction = onOpenConnectGitHub
                )
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                            modifier = Modifier.weight(1f)
                        )
                        NeonButton(
                            text = "+",
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.width(56.dp)
                        )
                    }

                    if (isLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(26.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { repo ->
                            GlowCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onSelectRepo(repo) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (repo.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (repo.isPrivate) palette.warning else palette.success,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = repo.name,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = repo.defaultBranch,
                                            color = palette.accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        IconButton(
                                            onClick = { deleteCandidate = repo },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = strings.delete,
                                                tint = palette.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (repo.description.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = repo.description,
                                            color = palette.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${repo.language.ifBlank { "Code" }} • ${repo.updatedAt.take(10)}",
                                            color = palette.textSecondary,
                                            fontSize = 11.sp
                                        )
                                        OutlineNeonButton(
                                            text = strings.releasesTitle,
                                            onClick = { onOpenReleases(repo) },
                                            modifier = Modifier.height(34.dp)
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

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var isPrivate by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { showCreateDialog = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.createRepo, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.repoName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(strings.repoDesc) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                        Text(strings.privateRepo, color = palette.textPrimary, fontSize = 13.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showCreateDialog = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.confirm,
                            icon = Icons.Rounded.Add,
                            enabled = name.isNotBlank(),
                            onClick = {
                                onCreateRepo(name, desc, isPrivate)
                                showCreateDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    val toDelete = deleteCandidate
    if (toDelete != null) {
        Dialog(onDismissRequest = { deleteCandidate = null }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = palette.error, cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("حذف المستودع من GitHub", color = palette.error, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "سيتم حذف المستودع ${toDelete.fullName} نهائياً من GitHub مع جميع ملفاته وفروعه وإصداراته وسجل Actions، وحذف المشاريع المرتبطة به من التطبيق. لا يمكن التراجع عن هذه العملية.",
                        color = palette.textPrimary,
                        fontSize = 13.sp
                    )
                    Text(
                        "يتطلب ذلك صلاحية delete_repo في Classic Token أو Administration (Read and write) في Fine-grained Token.",
                        color = palette.textSecondary,
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { deleteCandidate = null }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.delete,
                            accentOverride = palette.error,
                            onClick = {
                                val repo = toDelete
                                deleteCandidate = null
                                onDeleteRepo(repo)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

}

@Composable
fun BoxCenteredMessage(message: String, actionLabel: String, onAction: () -> Unit) {
    val palette = LocalNovaPalette.current
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, color = palette.textSecondary, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        NeonButton(text = actionLabel, onClick = onAction)
    }

}
