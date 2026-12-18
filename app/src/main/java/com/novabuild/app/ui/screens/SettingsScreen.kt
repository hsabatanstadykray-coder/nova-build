package com.novabuild.app.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.AppLanguage
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.model.NetlifyUser
import com.novabuild.app.model.NotificationSettings
import com.novabuild.app.model.ThemeMode
import com.novabuild.app.model.ThemeSettings
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaDialogState
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun SettingsScreen(
    language: AppLanguage,
    themeSettings: ThemeSettings,
    buildSettings: BuildSettings,
    notificationSettings: NotificationSettings,
    gitHubUser: GitHubUser?,
    netlifyUser: NetlifyUser?,
    appLockEnabled: Boolean,
    onSetLanguage: (AppLanguage) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onUpdateBuild: (BuildSettings) -> Unit,
    onUpdateNotifications: (NotificationSettings) -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenGitHubConnect: () -> Unit,
    onOpenNetlifyConnect: () -> Unit,
    onSetAppPin: (String?) -> Unit,
    onClearAccountData: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onOpenAbout: () -> Unit,
    onRequestConfirm: (NovaDialogState) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var showPinDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = strings.settingsTitle)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Appearance
            item {
                SettingsSectionCard(title = strings.sectionAppearance, icon = Icons.Rounded.Palette) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to strings.themeDark,
                            ThemeMode.LIGHT to strings.themeLight,
                            ThemeMode.SYSTEM to strings.themeSystem
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = themeSettings.themeMode == mode,
                                onClick = { onUpdateTheme(themeSettings.copy(themeMode = mode)) },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    OutlineNeonButton(
                        text = strings.themeCustomizerTitle,
                        icon = Icons.Rounded.Palette,
                        onClick = onOpenThemeCustomizer,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${strings.fontSize}: ${"%.0f".format(themeSettings.fontScale * 100)}%",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = themeSettings.fontScale,
                        onValueChange = { onUpdateTheme(themeSettings.copy(fontScale = it)) },
                        valueRange = 0.85f..1.25f,
                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                    )
                }
            }

            // 2. Language
            item {
                SettingsSectionCard(title = strings.sectionLanguage, icon = Icons.Rounded.Language) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.displayName, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            // 3. Accounts
            item {
                SettingsSectionCard(title = strings.sectionAccounts, icon = Icons.Rounded.Code) {
                    OutlineNeonButton(
                        text = "${strings.connectGitHub}: ${gitHubUser?.let { "@${it.login}" } ?: strings.notConnected}",
                        onClick = onOpenGitHubConnect,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlineNeonButton(
                        text = "${strings.connectNetlify}: ${netlifyUser?.fullName ?: strings.notConnected}",
                        onClick = onOpenNetlifyConnect,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. Build Options
            item {
                SettingsSectionCard(title = strings.sectionBuild, icon = Icons.Rounded.Build) {
                    Text("Flutter Channel", color = palette.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("stable", "beta", "master").forEach { ch ->
                            FilterChip(
                                selected = buildSettings.flutterChannel == ch,
                                onClick = { onUpdateBuild(buildSettings.copy(flutterChannel = ch)) },
                                label = { Text(ch, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text("Gradle Task & JDK", color = palette.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("assembleRelease", "assembleDebug").forEach { task ->
                            FilterChip(
                                selected = buildSettings.gradleTask == task,
                                onClick = { onUpdateBuild(buildSettings.copy(gradleTask = task)) },
                                label = { Text(task, fontSize = 11.sp) }
                            )
                        }
                        listOf("17", "21").forEach { jdk ->
                            FilterChip(
                                selected = buildSettings.jdkVersion == jdk,
                                onClick = { onUpdateBuild(buildSettings.copy(jdkVersion = jdk)) },
                                label = { Text("JDK $jdk", fontSize = 11.sp) }
                            )
                        }
                    }
                    SettingsSwitchRow("Auto-publish GitHub Release (.apk)", buildSettings.createReleaseByDefault) {
                        onUpdateBuild(buildSettings.copy(createReleaseByDefault = it))
                    }
                    SettingsSwitchRow("Skip secrets & keystores on upload", buildSettings.skipSensitiveFiles) {
                        onUpdateBuild(buildSettings.copy(skipSensitiveFiles = it))
                    }
                    SettingsSwitchRow("Run Flutter tests before APK build", buildSettings.runFlutterTests) {
                        onUpdateBuild(buildSettings.copy(runFlutterTests = it))
                    }
                }
            }

            // 5. Notifications
            item {
                SettingsSectionCard(title = strings.sectionNotifications, icon = Icons.Rounded.Notifications) {
                    SettingsSwitchRow("Enable Notifications", notificationSettings.enabled) { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onUpdateNotifications(notificationSettings.copy(enabled = enabled))
                    }
                    SettingsSwitchRow("Build Started", notificationSettings.buildStarted) {
                        onUpdateNotifications(notificationSettings.copy(buildStarted = it))
                    }
                    SettingsSwitchRow("Build Succeeded", notificationSettings.buildSuccess) {
                        onUpdateNotifications(notificationSettings.copy(buildSuccess = it))
                    }
                    SettingsSwitchRow("Build Failed", notificationSettings.buildFailure) {
                        onUpdateNotifications(notificationSettings.copy(buildFailure = it))
                    }
                    SettingsSwitchRow("Netlify Deployment", notificationSettings.netlifyDeploy) {
                        onUpdateNotifications(notificationSettings.copy(netlifyDeploy = it))
                    }
                }
            }

            // 6. Security
            item {
                SettingsSectionCard(title = strings.sectionSecurity, icon = Icons.Rounded.Shield) {
                    Text(
                        text = "Android Keystore AES-256-GCM active for GitHub & Netlify tokens.",
                        color = palette.success,
                        fontSize = 12.sp
                    )
                    SettingsSwitchRow(strings.appLock, appLockEnabled) { wantEnable ->
                        if (wantEnable) showPinDialog = true else onSetAppPin(null)
                    }
                    OutlineNeonButton(
                        text = strings.clearAccountData,
                        icon = Icons.Rounded.DeleteForever,
                        borderColor = palette.error,
                        onClick = {
                            onRequestConfirm(
                                NovaDialogState(
                                    title = strings.clearAccountData,
                                    message = "Delete all encrypted tokens, projects, and build history?",
                                    kind = DialogKind.WARNING,
                                    isDestructive = true,
                                    onConfirm = onClearAccountData
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 7. Backup & Restore
            item {
                SettingsSectionCard(title = strings.sectionBackup, icon = Icons.Rounded.Backup) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineNeonButton(
                            text = strings.exportBackup,
                            icon = Icons.Rounded.Backup,
                            onClick = { exportLauncher.launch("nova-build-backup.json") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlineNeonButton(
                            text = strings.importBackup,
                            icon = Icons.Rounded.Restore,
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 8. About
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenAbout) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.accent)
                        Spacer(Modifier.padding(6.dp))
                        Text(strings.aboutTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }

            item { Spacer(Modifier.height(92.dp)) }
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showPinDialog = false }) {
            GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent)
                        Spacer(Modifier.padding(4.dp))
                        Text(strings.appLock, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 8) pin = it },
                        label = { Text("Enter 4-8 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineNeonButton(strings.cancel, onClick = { showPinDialog = false }, modifier = Modifier.weight(1f))
                        NeonButton(
                            text = strings.save,
                            enabled = pin.length >= 4,
                            onClick = {
                                onSetAppPin(pin)
                                showPinDialog = false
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
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val palette = LocalNovaPalette.current
    GlowCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = palette.accent)
                Spacer(Modifier.padding(4.dp))
                Text(title, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalNovaPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = palette.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
