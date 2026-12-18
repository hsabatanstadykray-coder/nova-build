package com.novabuild.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BuildRecord
import com.novabuild.app.model.GitHubRepo
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.model.OperationType
import com.novabuild.app.ui.components.BottomNavTab
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaBottomBar
import com.novabuild.app.ui.components.NovaDialogState
import com.novabuild.app.ui.components.NovaMessageDialog
import com.novabuild.app.ui.components.UploadProgressDialog
import com.novabuild.app.ui.screens.AboutScreen
import com.novabuild.app.ui.screens.BuildHistoryScreen
import com.novabuild.app.ui.screens.BuildProgressScreen
import com.novabuild.app.ui.screens.BuildSuccessScreen
import com.novabuild.app.ui.screens.DashboardScreen
import com.novabuild.app.ui.screens.GitHubConnectScreen
import com.novabuild.app.ui.screens.GitHubReposScreen
import com.novabuild.app.ui.screens.NetlifyConnectScreen
import com.novabuild.app.ui.screens.NetlifyDeployScreen
import com.novabuild.app.ui.screens.NewProjectWizardScreen
import com.novabuild.app.ui.screens.NotificationsScreen
import com.novabuild.app.ui.screens.PinLockScreen
import com.novabuild.app.ui.screens.ProjectDetailScreen
import com.novabuild.app.ui.screens.ProjectsScreen
import com.novabuild.app.ui.screens.ReleasesScreen
import com.novabuild.app.ui.screens.RepoBrowserScreen
import com.novabuild.app.ui.screens.SettingsScreen
import com.novabuild.app.ui.screens.SplashScreen
import com.novabuild.app.ui.screens.ThemeCustomizerScreen
import com.novabuild.app.ui.screens.ToolsScreen
import com.novabuild.app.viewmodel.NovaViewModel

object Routes {
    const val SPLASH = "splash"
    const val DASHBOARD = "dashboard"
    const val PROJECTS = "projects"
    const val PROJECT_DETAIL = "project_detail/{projectId}"
    const val NEW_PROJECT = "new_project"
    const val BUILD_PROGRESS = "build_progress/{recordId}"
    const val BUILD_SUCCESS = "build_success/{recordId}"
    const val GITHUB_CONNECT = "github_connect"
    const val GITHUB_REPOS = "github_repos"
    const val REPO_BROWSER = "repo_browser"
    const val RELEASES = "releases"
    const val NETLIFY_CONNECT = "netlify_connect"
    const val NETLIFY_DEPLOY = "netlify_deploy"
    const val BUILD_HISTORY = "build_history"
    const val NOTIFICATIONS = "notifications"
    const val TOOLS = "tools"
    const val THEME_CUSTOMIZER = "theme_customizer"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

@Composable
fun NovaNavRoot(viewModel: NovaViewModel) {
    val navController = rememberNavController()
    val strings = LocalStrings.current

    val language by viewModel.language.collectAsState()
    val themeSettings by viewModel.themeSettings.collectAsState()
    val buildSettings by viewModel.buildSettings.collectAsState()
    val notificationSettings by viewModel.notificationSettings.collectAsState()
    val gitHubUser by viewModel.gitHubUser.collectAsState()
    val verifiedGhPreview by viewModel.verifiedGitHubPreview.collectAsState()
    val ghLoading by viewModel.gitHubLoading.collectAsState()
    val repos by viewModel.repos.collectAsState()
    val selectedRepo by viewModel.selectedRepo.collectAsState()
    val repoBranches by viewModel.repoBranches.collectAsState()
    val repoContents by viewModel.repoContents.collectAsState()
    val repoReleases by viewModel.repoReleases.collectAsState()

    val netlifyUser by viewModel.netlifyUser.collectAsState()
    val verifiedNetlifyPreview by viewModel.verifiedNetlifyPreview.collectAsState()
    val netlifyLoading by viewModel.netlifyLoading.collectAsState()
    val netlifySites by viewModel.netlifySites.collectAsState()
    val netlifyDeploys by viewModel.netlifyDeploys.collectAsState()

    val projects by viewModel.projects.collectAsState()
    val records by viewModel.records.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val dialogState by viewModel.dialogState.collectAsState()
    val uploadProgress by viewModel.uploadProgress.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val lastDownloadedApk by viewModel.lastDownloadedApk.collectAsState()
    val appLockEnabled by viewModel.appLockEnabled.collectAsState()

    var pinUnlocked by remember { mutableStateOf(false) }

    if (appLockEnabled && !pinUnlocked) {
        PinLockScreen(
            onVerifyPin = { viewModel.verifyPin(it) },
            onUnlocked = { pinUnlocked = true }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val bottomTab = when (currentRoute) {
        Routes.DASHBOARD -> BottomNavTab.HOME
        Routes.PROJECTS -> BottomNavTab.PROJECTS
        Routes.NETLIFY_DEPLOY -> BottomNavTab.NETLIFY
        Routes.SETTINGS -> BottomNavTab.SETTINGS
        else -> null
    }

    fun openRecordScreen(rec: BuildRecord) {
        when {
            rec.operationType == OperationType.NETLIFY_DEPLOY -> {
                navController.navigate(Routes.NETLIFY_DEPLOY)
            }
            rec.status == OperationStatus.SUCCESS && rec.apkDownloadUrl.isNotBlank() -> {
                navController.navigate("build_success/${rec.id}")
            }
            else -> {
                navController.navigate("build_progress/${rec.id}")
            }
        }
    }

    NovaBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH,
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(180)) }
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        gitHubUser = gitHubUser,
                        netlifyUser = netlifyUser,
                        projects = projects,
                        records = records,
                        netlifySites = netlifySites,
                        unreadNotifications = notifications.count { !it.isRead },
                        onNewProject = { navController.navigate(Routes.NEW_PROJECT) },
                        onOpenGitHubConnect = { navController.navigate(Routes.GITHUB_CONNECT) },
                        onOpenNetlifyConnect = { navController.navigate(Routes.NETLIFY_CONNECT) },
                        onOpenProjects = {
                            navController.navigate(Routes.PROJECTS) { launchSingleTop = true }
                        },
                        onOpenBuildSelect = {
                            if (projects.isNotEmpty()) {
                                navController.navigate(Routes.PROJECTS) { launchSingleTop = true }
                            } else {
                                navController.navigate(Routes.NEW_PROJECT)
                            }
                        },
                        onOpenNetlifyDeploy = {
                            navController.navigate(Routes.NETLIFY_DEPLOY) { launchSingleTop = true }
                        },
                        onOpenRepos = { navController.navigate(Routes.GITHUB_REPOS) },
                        onOpenHistory = { navController.navigate(Routes.BUILD_HISTORY) },
                        onOpenTools = { navController.navigate(Routes.TOOLS) },
                        onOpenThemeCustomizer = { navController.navigate(Routes.THEME_CUSTOMIZER) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                        onOpenRecord = { openRecordScreen(it) },
                        onClearRecentBuilds = {
                            if (records.isNotEmpty()) {
                                viewModel.showDialog(
                                    NovaDialogState(
                                        title = strings.clearHistory,
                                        message = strings.clearHistoryConfirm,
                                        kind = DialogKind.WARNING,
                                        confirmLabel = strings.delete,
                                        cancelLabel = strings.cancel,
                                        isDestructive = true,
                                        onConfirm = { viewModel.clearBuildHistory() }
                                    )
                                )
                            }
                        }
                    )
                }

                composable(Routes.PROJECTS) {
                    ProjectsScreen(
                        projects = projects,
                        onNewProject = { navController.navigate(Routes.NEW_PROJECT) },
                        onOpenProject = { navController.navigate("project_detail/${it.id}") },
                        onBuildProject = { proj ->
                            viewModel.triggerBuildForProject(proj) { recId ->
                                navController.navigate("build_progress/$recId")
                            }
                        },
                        onOpenReleases = { proj ->
                            if (proj.repoOwner.isNotBlank() && proj.repoName.isNotBlank()) {
                                viewModel.selectGitHubRepo(
                                    GitHubRepo(
                                        id = 0,
                                        name = proj.repoName,
                                        fullName = proj.fullRepoName,
                                        ownerLogin = proj.repoOwner,
                                        description = proj.description,
                                        isPrivate = proj.isPrivate,
                                        defaultBranch = proj.branch,
                                        updatedAt = "",
                                        htmlUrl = "https://github.com/${proj.fullRepoName}",
                                        language = "",
                                        sizeKb = 0
                                    )
                                )
                                navController.navigate(Routes.RELEASES)
                            }
                        },
                        onDeleteProject = { proj, deleteRemote -> viewModel.deleteProject(proj, deleteRemote) }
                    )
                }

                composable(
                    route = Routes.PROJECT_DETAIL,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                ) { backStack ->
                    val projectId = backStack.arguments?.getString("projectId").orEmpty()
                    val project = projects.firstOrNull { it.id == projectId }
                    if (project != null) {
                        ProjectDetailScreen(
                            project = project,
                            projectRecords = records.filter { it.projectId == project.id },
                            onBack = { navController.popBackStack() },
                            onUpdateProject = { viewModel.localStore.upsertProject(it) },
                            onBuildApk = { proj ->
                                viewModel.triggerBuildForProject(proj) { recId ->
                                    navController.navigate("build_progress/$recId")
                                }
                            },
                            onBrowseRepo = { proj ->
                                if (proj.repoOwner.isNotBlank()) {
                                    viewModel.selectGitHubRepo(
                                        GitHubRepo(
                                            id = 0,
                                            name = proj.repoName,
                                            fullName = proj.fullRepoName,
                                            ownerLogin = proj.repoOwner,
                                            description = proj.description,
                                            isPrivate = proj.isPrivate,
                                            defaultBranch = proj.branch,
                                            updatedAt = "",
                                            htmlUrl = "https://github.com/${proj.fullRepoName}",
                                            language = "",
                                            sizeKb = 0
                                        )
                                    )
                                    navController.navigate(Routes.REPO_BROWSER)
                                }
                            },
                            onOpenReleases = { proj ->
                                if (proj.repoOwner.isNotBlank()) {
                                    viewModel.selectGitHubRepo(
                                        GitHubRepo(
                                            id = 0,
                                            name = proj.repoName,
                                            fullName = proj.fullRepoName,
                                            ownerLogin = proj.repoOwner,
                                            description = proj.description,
                                            isPrivate = proj.isPrivate,
                                            defaultBranch = proj.branch,
                                            updatedAt = "",
                                            htmlUrl = "https://github.com/${proj.fullRepoName}",
                                            language = "",
                                            sizeKb = 0
                                        )
                                    )
                                    navController.navigate(Routes.RELEASES)
                                }
                            },
                            onOpenRecord = { openRecordScreen(it) }
                        )
                    }
                }

                composable(Routes.NEW_PROJECT) {
                    NewProjectWizardScreen(
                        repos = repos,
                        buildSettings = buildSettings,
                        onBack = { navController.popBackStack() },
                        onInspectSource = { srcType, uri, ghUrl, exRepo, name, branch ->
                            viewModel.inspectProjectSource(srcType, uri, ghUrl, exRepo, name, branch)
                        },
                        onRequestConfirm = { viewModel.showDialog(it) },
                        onStartOperation = { pName, desc, srcType, uri, ghUrl, createNew, exRepo, newRName, priv, br, pType, yaml, triggerBuild ->
                            viewModel.startWizardOperation(
                                projectName = pName,
                                description = desc,
                                sourceType = srcType,
                                sourceUri = uri,
                                githubImportUrl = ghUrl,
                                createNewRepo = createNew,
                                existingRepo = exRepo,
                                newRepoName = newRName,
                                isPrivate = priv,
                                branch = br,
                                projectType = pType,
                                workflowYaml = yaml,
                                triggerBuild = triggerBuild
                            ) { recId ->
                                navController.navigate("build_progress/$recId") {
                                    popUpTo(Routes.NEW_PROJECT) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(
                    route = Routes.BUILD_PROGRESS,
                    arguments = listOf(navArgument("recordId") { type = NavType.StringType })
                ) { backStack ->
                    val recId = backStack.arguments?.getString("recordId").orEmpty()
                    val rec = records.firstOrNull { it.id == recId }
                    BuildProgressScreen(
                        record = rec,
                        onBack = { navController.popBackStack() },
                        onRefreshStatus = { viewModel.refreshBuildRecord(it) },
                        onBuildSucceeded = { succeeded ->
                            navController.navigate("build_success/${succeeded.id}") {
                                popUpTo("build_progress/${succeeded.id}") { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = Routes.BUILD_SUCCESS,
                    arguments = listOf(navArgument("recordId") { type = NavType.StringType })
                ) { backStack ->
                    val recId = backStack.arguments?.getString("recordId").orEmpty()
                    val rec = records.firstOrNull { it.id == recId }
                    if (rec != null) {
                        BuildSuccessScreen(
                            record = rec,
                            downloadProgress = downloadProgress,
                            downloadedApk = lastDownloadedApk,
                            onBack = { navController.popBackStack() },
                            onDownloadApk = { viewModel.downloadBuildApk(it) },
                            onViewDetails = { navController.navigate("build_progress/${it.id}") },
                            onRebuild = { r ->
                                val proj = projects.firstOrNull { it.id == r.projectId }
                                if (proj != null) {
                                    viewModel.triggerBuildForProject(proj) { newRecId ->
                                        navController.navigate("build_progress/$newRecId")
                                    }
                                }
                            },
                            onBackToHome = {
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.DASHBOARD) { inclusive = true }
                                }
                            },
                            onShowDialog = { viewModel.showDialog(it) }
                        )
                    }
                }

                composable(Routes.GITHUB_CONNECT) {
                    GitHubConnectScreen(
                        connectedUser = gitHubUser,
                        previewUser = verifiedGhPreview,
                        isLoading = ghLoading,
                        onBack = { navController.popBackStack() },
                        onVerifyToken = { token, save -> viewModel.verifyGitHubToken(token, save) },
                        onRequestConfirmDialog = { viewModel.showDialog(it) },
                        onDisconnect = { viewModel.disconnectGitHub() },
                        onOpenRepos = { navController.navigate(Routes.GITHUB_REPOS) }
                    )
                }

                composable(Routes.GITHUB_REPOS) {
                    GitHubReposScreen(
                        repos = repos,
                        isLoading = ghLoading,
                        isConnected = gitHubUser != null,
                        onBack = { navController.popBackStack() },
                        onRefresh = { viewModel.refreshGitHubRepos() },
                        onCreateRepo = { name, desc, priv -> viewModel.createGitHubRepo(name, desc, priv) },
                        onSelectRepo = { repo ->
                            viewModel.selectGitHubRepo(repo)
                            navController.navigate(Routes.REPO_BROWSER)
                        },
                        onOpenReleases = { repo ->
                            viewModel.selectGitHubRepo(repo)
                            navController.navigate(Routes.RELEASES)
                        },
                        onOpenConnectGitHub = { navController.navigate(Routes.GITHUB_CONNECT) }
                    )
                }

                composable(Routes.REPO_BROWSER) {
                    val repo = selectedRepo ?: repos.firstOrNull()
                    if (repo != null) {
                        RepoBrowserScreen(
                            repo = repo,
                            branches = repoBranches,
                            contents = repoContents,
                            isLoading = ghLoading,
                            onBack = { navController.popBackStack() },
                            onLoadPath = { branch, path -> viewModel.loadRepoDetails(repo.ownerLogin, repo.name, branch, path) },
                            onCreateBranch = { newBr, sha -> viewModel.createGitHubBranch(repo.ownerLogin, repo.name, newBr, sha) },
                            onUploadFiles = { br, path, uris -> viewModel.uploadFilesToRepo(repo.ownerLogin, repo.name, br, path, uris) },
                            onCreateFolder = { br, path, name -> viewModel.createRepoFolder(repo.ownerLogin, repo.name, br, path, name) },
                            onDeleteFile = { br, path, item -> viewModel.deleteRepoFile(repo.ownerLogin, repo.name, br, path, item) },
                            onReadFile = { path, br -> viewModel.readRepoFileText(repo.ownerLogin, repo.name, path, br) },
                            onSaveFile = { br, path, txt, sha -> viewModel.saveRepoFileText(repo.ownerLogin, repo.name, br, path, txt, sha) }
                        )
                    }
                }

                composable(Routes.RELEASES) {
                    val repo = selectedRepo ?: repos.firstOrNull()
                    if (repo != null) {
                        ReleasesScreen(
                            repo = repo,
                            releases = repoReleases,
                            isLoading = ghLoading,
                            onBack = { navController.popBackStack() },
                            onRefresh = { viewModel.loadReleases(repo.ownerLogin, repo.name) },
                            onCreateRelease = { tag, title, notes, apkUri ->
                                viewModel.createRelease(repo.ownerLogin, repo.name, tag, title, notes, apkUri)
                            },
                            onDeleteRelease = { relId -> viewModel.deleteRelease(repo.ownerLogin, repo.name, relId) },
                            onDownloadAsset = { rec -> viewModel.downloadBuildApk(rec) },
                            onRequestConfirm = { viewModel.showDialog(it) }
                        )
                    }
                }

                composable(Routes.NETLIFY_CONNECT) {
                    NetlifyConnectScreen(
                        connectedUser = netlifyUser,
                        previewUser = verifiedNetlifyPreview,
                        sites = netlifySites,
                        isLoading = netlifyLoading,
                        onBack = { navController.popBackStack() },
                        onVerifyToken = { token, save -> viewModel.verifyNetlifyToken(token, save) },
                        onDisconnect = { viewModel.disconnectNetlify() },
                        onOpenDeploy = { navController.navigate(Routes.NETLIFY_DEPLOY) },
                        onRequestConfirm = { viewModel.showDialog(it) }
                    )
                }

                composable(Routes.NETLIFY_DEPLOY) {
                    NetlifyDeployScreen(
                        isConnected = netlifyUser != null,
                        isLoading = netlifyLoading,
                        sites = netlifySites,
                        deploys = netlifyDeploys,
                        onOpenConnect = { navController.navigate(Routes.NETLIFY_CONNECT) },
                        onRefreshSites = { viewModel.refreshNetlifySites() },
                        onSelectSite = { viewModel.loadSiteDeploys(it.id) },
                        onDeploy = { site, name, folder, zip -> viewModel.deployToNetlify(site, name, folder, zip) },
                        onShowDialog = { viewModel.showDialog(it) }
                    )
                }

                composable(Routes.BUILD_HISTORY) {
                    BuildHistoryScreen(
                        records = records,
                        onBack = { navController.popBackStack() },
                        onOpenRecord = { openRecordScreen(it) },
                        onDownloadApk = { viewModel.downloadBuildApk(it) },
                        onDeleteRecord = { viewModel.deleteBuildRecord(it) },
                        onClearHistory = {
                            if (records.isNotEmpty()) {
                                viewModel.showDialog(
                                    NovaDialogState(
                                        title = strings.clearHistory,
                                        message = strings.clearHistoryConfirm,
                                        kind = DialogKind.WARNING,
                                        confirmLabel = strings.delete,
                                        cancelLabel = strings.cancel,
                                        isDestructive = true,
                                        onConfirm = { viewModel.clearBuildHistory() }
                                    )
                                )
                            }
                        }
                    )
                }

                composable(Routes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notifications = notifications,
                        onBack = { navController.popBackStack() },
                        onMarkAllRead = { viewModel.localStore.markAllNotificationsRead() },
                        onClearAll = { viewModel.localStore.clearNotifications() },
                        onNotificationClick = { notif ->
                            val rec = records.firstOrNull { it.id == notif.relatedRecordId }
                            if (rec != null) openRecordScreen(rec)
                        }
                    )
                }

                composable(Routes.TOOLS) {
                    ToolsScreen(
                        buildSettings = buildSettings,
                        records = records,
                        repos = repos,
                        onBack = { navController.popBackStack() },
                        onOpenReleases = {
                            if (selectedRepo != null || repos.isNotEmpty()) navController.navigate(Routes.RELEASES)
                            else navController.navigate(Routes.GITHUB_REPOS)
                        },
                        onOpenRepos = { navController.navigate(Routes.GITHUB_REPOS) },
                        onPushWorkflowToRepo = { repo, yaml ->
                            viewModel.saveRepoFileText(
                                owner = repo.ownerLogin,
                                repo = repo.name,
                                branch = repo.defaultBranch,
                                path = ".github/workflows/nova-build.yml",
                                content = yaml,
                                sha = null
                            )
                        },
                        onShowDialog = { viewModel.showDialog(it) }
                    )
                }

                composable(Routes.THEME_CUSTOMIZER) {
                    ThemeCustomizerScreen(
                        currentSettings = themeSettings,
                        onBack = { navController.popBackStack() },
                        onUpdateSettings = { viewModel.saveThemeSettings(it) }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        language = language,
                        themeSettings = themeSettings,
                        buildSettings = buildSettings,
                        notificationSettings = notificationSettings,
                        gitHubUser = gitHubUser,
                        netlifyUser = netlifyUser,
                        appLockEnabled = appLockEnabled,
                        onSetLanguage = { viewModel.setLanguage(it) },
                        onUpdateTheme = { viewModel.saveThemeSettings(it) },
                        onUpdateBuild = { viewModel.saveBuildSettings(it) },
                        onUpdateNotifications = { viewModel.saveNotificationSettings(it) },
                        onOpenThemeCustomizer = { navController.navigate(Routes.THEME_CUSTOMIZER) },
                        onOpenGitHubConnect = { navController.navigate(Routes.GITHUB_CONNECT) },
                        onOpenNetlifyConnect = { navController.navigate(Routes.NETLIFY_CONNECT) },
                        onSetAppPin = { viewModel.setAppPin(it) },
                        onClearAccountData = { viewModel.clearAllAccountData() },
                        onExportBackup = { viewModel.exportBackupToUri(it) },
                        onImportBackup = { viewModel.importBackupFromUri(it) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onRequestConfirm = { viewModel.showDialog(it) }
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(onBack = { navController.popBackStack() })
                }
            }

            if (bottomTab != null) {
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    NovaBottomBar(
                        selectedTab = bottomTab,
                        onSelectTab = { tab ->
                            val target = when (tab) {
                                BottomNavTab.HOME -> Routes.DASHBOARD
                                BottomNavTab.PROJECTS -> Routes.PROJECTS
                                BottomNavTab.NETLIFY -> Routes.NETLIFY_DEPLOY
                                BottomNavTab.SETTINGS -> Routes.SETTINGS
                            }
                            if (currentRoute != target) {
                                navController.navigate(target) {
                                    popUpTo(Routes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }

            UploadProgressDialog(uploadProgress)

            dialogState?.let { dlg ->
                NovaMessageDialog(
                    state = dlg,
                    onDismiss = { viewModel.dismissDialog() }
                )
            }
        }
    }
}
