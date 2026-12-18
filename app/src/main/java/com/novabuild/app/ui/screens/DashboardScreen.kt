package com.novabuild.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.model.NetlifySite
import com.novabuild.app.model.NetlifyUser
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.model.ProjectItem
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.HexRocketLogo
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NetworkAvatar
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.StatusBadge
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun DashboardScreen(
    gitHubUser: GitHubUser?,
    netlifyUser: NetlifyUser?,
    projects: List<ProjectItem>,
    records: List<BuildRecord>,
    netlifySites: List<NetlifySite>,
    unreadNotifications: Int,
    onNewProject: () -> Unit,
    onOpenGitHubConnect: () -> Unit,
    onOpenNetlifyConnect: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenBuildSelect: () -> Unit,
    onOpenNetlifyDeploy: () -> Unit,
    onOpenRepos: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenRecord: (BuildRecord) -> Unit,
    onClearRecentBuilds: () -> Unit = {}
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    val buildSuccessCount = records.count { it.operationType == OperationType.BUILD_APK && it.status == OperationStatus.SUCCESS }
    val buildFailCount = records.count { it.operationType == OperationType.BUILD_APK && it.status == OperationStatus.FAILED }
    val readyApkCount = records.count { it.apkDownloadUrl.isNotBlank() }
    val deployCount = netlifySites.size.coerceAtLeast(
        records.count { it.operationType == OperationType.NETLIFY_DEPLOY && it.status == OperationStatus.SUCCESS }
    )

    val recentBuilds = records.filter { it.operationType == OperationType.BUILD_APK || it.operationType == OperationType.UPLOAD }.take(4)
    val recentDeploys = records.filter { it.operationType == OperationType.NETLIFY_DEPLOY }.take(3)

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(
            title = strings.appName,
            subtitle = strings.dashboardSubtitle,
            unreadNotifications = unreadNotifications,
            onNotificationsClick = onOpenNotifications,
            trailingAction = {
                IconButton(
                    onClick = onOpenThemeCustomizer,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.cardSurface)
                        .border(1.dp, palette.accent.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = strings.themeCustomizerTitle,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Welcome & Account Banner
            item {
                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (gitHubUser != null) {
                            NetworkAvatar(url = gitHubUser.avatarUrl, fallbackLetter = gitHubUser.login, size = 50.dp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentSoft)
                                    .border(1.dp, palette.accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = palette.accent)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (gitHubUser != null) "${strings.welcomeUser}, ${gitHubUser.name}" else strings.welcomeGuest,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (gitHubUser != null) "@${gitHubUser.login} • ${strings.connected}" else strings.readyToLaunchDesc,
                                color = if (gitHubUser != null) palette.success else palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Hero Launch Card
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HexRocketLogo(size = 68.dp, animatePulse = true)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.readyToLaunch,
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.readyToLaunchDesc,
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        NeonButton(
                            text = strings.newProject,
                            onClick = onNewProject,
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Stats Row (Projects / Success / Failed / Ready APKs / Netlify Sites)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniCard(
                        value = projects.size.toString(),
                        label = strings.statsProjects,
                        accent = palette.accent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        value = buildSuccessCount.toString(),
                        label = strings.statsSuccessBuilds,
                        accent = palette.success,
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        value = buildFailCount.toString(),
                        label = strings.statsFailedBuilds,
                        accent = palette.error,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniCard(
                        value = readyApkCount.toString(),
                        label = strings.statsReadyApks,
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        value = deployCount.toString(),
                        label = strings.statsNetlifySites,
                        accent = Color(0xFF06B6D4),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Account Connection Cards (GitHub & Netlify)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ConnectionMiniCard(
                        title = strings.connectGitHub,
                        status = if (gitHubUser != null) "@${gitHubUser.login}" else strings.notConnected,
                        connected = gitHubUser != null,
                        icon = Icons.Rounded.Code,
                        accent = Color(0xFFA855F7),
                        onClick = onOpenGitHubConnect,
                        modifier = Modifier.weight(1f)
                    )
                    ConnectionMiniCard(
                        title = strings.connectNetlify,
                        status = netlifyUser?.fullName ?: strings.notConnected,
                        connected = netlifyUser != null,
                        icon = Icons.Rounded.Language,
                        accent = Color(0xFF06B6D4),
                        onClick = onOpenNetlifyConnect,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 6 Quick Shortcut Cards + Extra Tools
            item {
                Text(
                    text = strings.quickActions,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(Modifier.height(8.dp))
                val actions = listOf(
                    Triple(strings.myProjects, Icons.Rounded.Folder, onOpenProjects),
                    Triple(strings.createNewProject, Icons.Rounded.RocketLaunch, onNewProject),
                    Triple(strings.buildApk, Icons.Rounded.Build, onOpenBuildSelect),
                    Triple(strings.deployNetlify, Icons.Rounded.CloudUpload, onOpenNetlifyDeploy),
                    Triple(strings.githubRepos, Icons.Rounded.Source, onOpenRepos),
                    Triple(strings.buildHistory, Icons.Rounded.History, onOpenHistory)
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    actions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (title, icon, action) ->
                                QuickActionCard(
                                    title = title,
                                    icon = icon,
                                    onClick = action,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    QuickActionCard(
                        title = strings.extraTools,
                        icon = Icons.Rounded.Construction,
                        onClick = onOpenTools,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Recent Builds
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.recentBuilds,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (recentBuilds.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).then(
                                Modifier.padding(0.dp)
                            )
                        ) {
                            IconButton(onClick = onClearRecentBuilds, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    Icons.Rounded.DeleteSweep,
                                    contentDescription = strings.clearHistory,
                                    tint = palette.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (recentBuilds.isEmpty()) {
                item {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.noRecentOperations,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(recentBuilds, key = { it.id }) { rec ->
                    OperationSummaryRow(record = rec, onClick = { onOpenRecord(rec) })
                }
            }

            // Recent Netlify Deploys
            if (recentDeploys.isNotEmpty()) {
                item {
                    Text(
                        text = strings.recentDeploys,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(recentDeploys, key = { it.id }) { rec ->
                    OperationSummaryRow(record = rec, onClick = { onOpenRecord(rec) })
                }
            }

            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

@Composable
private fun StatMiniCard(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalNovaPalette.current
    GlowCard(modifier = modifier, borderColor = accent, cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConnectionMiniCard(
    title: String,
    status: String,
    connected: Boolean,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNovaPalette.current
    GlowCard(
        modifier = modifier,
        borderColor = if (connected) palette.success else accent,
        cornerRadius = 16.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = status,
                    color = if (connected) palette.success else palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (connected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNovaPalette.current
    GlowCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OperationSummaryRow(
    record: BuildRecord,
    onClick: () -> Unit
) {
    val palette = LocalNovaPalette.current
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (record.operationType == OperationType.NETLIFY_DEPLOY) Icons.Rounded.CloudDone else Icons.Rounded.Build,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (record.runNumber > 0) "${record.projectName} • #${record.runNumber}" else record.projectName,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = record.repoFullName.ifBlank { record.netlifyUrl }.ifBlank { FormatUtils.formatDateTime(record.startedAt) },
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusBadge(status = record.status)
        }
    }
}
