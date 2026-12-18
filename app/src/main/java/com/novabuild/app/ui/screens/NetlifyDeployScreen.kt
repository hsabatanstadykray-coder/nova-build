package com.novabuild.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.NetlifyDeploy
import com.novabuild.app.model.NetlifySite
import com.novabuild.app.ui.components.DialogKind
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaDialogState
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun NetlifyDeployScreen(
    isConnected: Boolean,
    isLoading: Boolean,
    sites: List<NetlifySite>,
    deploys: List<NetlifyDeploy>,
    onOpenConnect: () -> Unit,
    onRefreshSites: () -> Unit,
    onSelectSite: (NetlifySite) -> Unit,
    onDeploy: (existingSite: NetlifySite?, newSiteName: String, folderUri: Uri?, zipUri: Uri?) -> Unit,
    onShowDialog: (NovaDialogState) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val netlifyAccent = Color(0xFF06B6D4)

    var createNewSite by remember { mutableStateOf(sites.isEmpty()) }
    var selectedSite by remember(sites) { mutableStateOf(sites.firstOrNull()) }
    var newSiteName by remember { mutableStateOf("") }
    var pickedFolderUri by remember { mutableStateOf<Uri?>(null) }
    var pickedZipUri by remember { mutableStateOf<Uri?>(null) }
    var pickedLabel by remember { mutableStateOf("") }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            pickedFolderUri = uri
            pickedZipUri = null
            pickedLabel = DocumentFile.fromTreeUri(context, uri)?.name ?: "Web Folder"
        }
    }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedZipUri = uri
            pickedFolderUri = null
            pickedLabel = DocumentFile.fromSingleUri(context, uri)?.name ?: "site.zip"
        }
    }

    LaunchedEffect(isConnected) {
        if (isConnected && sites.isEmpty()) onRefreshSites()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(
            title = strings.netlifyDeployTitle,
            subtitle = "Netlify Static Web Hosting",
            trailingAction = {
                if (isConnected) {
                    IconButton(onClick = onRefreshSites) {
                        Icon(Icons.Rounded.Refresh, contentDescription = strings.refresh, tint = netlifyAccent)
                    }
                }
            }
        )

        if (!isConnected) {
            BoxCenteredMessage(
                message = strings.netlifyConnectDesc,
                actionLabel = strings.connectNetlify,
                onAction = onOpenConnect
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = netlifyAccent) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("1. Select Web Folder or ZIP", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlineNeonButton(
                                    text = strings.deployFolder,
                                    icon = Icons.Rounded.FolderOpen,
                                    borderColor = netlifyAccent,
                                    onClick = { folderPicker.launch(null) },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlineNeonButton(
                                    text = strings.deployZip,
                                    icon = Icons.Rounded.Archive,
                                    borderColor = netlifyAccent,
                                    onClick = { zipPicker.launch(arrayOf("application/zip", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pickedLabel.isNotBlank()) {
                                Text("Selected: $pickedLabel", color = palette.success, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = "Note: Netlify deploys static websites (HTML/CSS/JS/dist). Native APK builds run on GitHub Actions.",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                item {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("2. Target Site", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !createNewSite,
                                    onClick = { createNewSite = false },
                                    label = { Text(strings.selectSite) }
                                )
                                FilterChip(
                                    selected = createNewSite,
                                    onClick = { createNewSite = true },
                                    label = { Text(strings.createNewSite) }
                                )
                            }
                            if (createNewSite) {
                                OutlinedTextField(
                                    value = newSiteName,
                                    onValueChange = { newSiteName = it },
                                    label = { Text("Subdomain name (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (isLoading) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                    CircularProgressIndicator(color = netlifyAccent, modifier = Modifier.size(24.dp))
                                }
                            }
                            NeonButton(
                                text = strings.publishNow,
                                icon = Icons.Rounded.CloudUpload,
                                accentOverride = netlifyAccent,
                                enabled = !isLoading && (pickedFolderUri != null || pickedZipUri != null) && (createNewSite || selectedSite != null),
                                onClick = {
                                    onDeploy(
                                        if (createNewSite) null else selectedSite,
                                        newSiteName,
                                        pickedFolderUri,
                                        pickedZipUri
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    Text("${strings.statsNetlifySites} (${sites.size})", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                items(sites, key = { it.id }) { site ->
                    val sel = selectedSite?.id == site.id && !createNewSite
                    GlowCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (sel) netlifyAccent else palette.accent.copy(alpha = 0.35f),
                        onClick = {
                            createNewSite = false
                            selectedSite = site
                            onSelectSite(site)
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = sel, onClick = null)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(site.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("ID: ${site.id}", color = palette.textSecondary, fontSize = 11.sp)
                                }
                                Text(site.state, color = palette.success, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            val liveUrl = site.sslUrl.ifBlank { site.url }
                            Text(liveUrl, color = netlifyAccent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Updated: ${site.updatedAt.take(16).replace("T", " ")}", color = palette.textSecondary, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlineNeonButton(
                                    text = strings.openSite,
                                    icon = Icons.Rounded.OpenInBrowser,
                                    borderColor = netlifyAccent,
                                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl))) },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Netlify URL", liveUrl))
                                    onShowDialog(NovaDialogState(strings.linkCopied, liveUrl, DialogKind.SUCCESS))
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyLink, tint = palette.accent)
                                }
                                IconButton(onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, liveUrl)
                                    }
                                    context.startActivity(Intent.createChooser(intent, strings.shareLink))
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = strings.shareLink, tint = palette.accent)
                                }
                            }
                            if (site.adminUrl.isNotBlank()) {
                                OutlineNeonButton(
                                    text = strings.adminPanel,
                                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.adminUrl))) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (deploys.isNotEmpty()) {
                    item {
                        Text(strings.recentDeploys, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    items(deploys.take(8), key = { it.id }) { dep ->
                        GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dep.sslUrl.ifBlank { dep.url }, color = netlifyAccent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(dep.createdAt.take(16).replace("T", " "), color = palette.textSecondary, fontSize = 11.sp)
                                }
                                Text(
                                    text = dep.state,
                                    color = if (dep.state == "ready") palette.success else if (dep.state == "error") palette.error else palette.warning,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }
}
