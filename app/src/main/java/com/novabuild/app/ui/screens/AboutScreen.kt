package com.novabuild.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.BuildConfig
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.HexRocketLogo
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(title = strings.aboutTitle, showBack = true, onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HexRocketLogo(size = 104.dp, animatePulse = true)
                        Spacer(Modifier.height(12.dp))
                        Text(strings.appName, color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                        Text("v${BuildConfig.VERSION_NAME}", color = palette.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(strings.splashSubtitle, color = palette.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }

                GlowCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        InfoLine(strings.developerLabel, "Nova Build Studio")
                        InfoLine("GitHub Repository", "hsabatanstadykray-coder/nova-build")
                        InfoLine("Engine", "Kotlin + Jetpack Compose + Material 3")
                        InfoLine("Cloud Builders", "GitHub Actions REST API & Netlify API v1")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = "GitHub",
                        icon = Icons.Rounded.Code,
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/hsabatanstadykray-coder/nova-build")))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = "Support",
                        icon = Icons.Rounded.SupportAgent,
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/hsabatanstadykray-coder/nova-build/issues")))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = "Website",
                        icon = Icons.Rounded.Language,
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/hsabatanstadykray-coder")))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = "Rate / Star",
                        icon = Icons.Rounded.Star,
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/hsabatanstadykray-coder/nova-build")))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                NeonButton(
                    text = strings.shareApp,
                    icon = Icons.Rounded.Share,
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Nova Build — Build Android APKs via GitHub Actions & Deploy to Netlify:\nhttps://github.com/hsabatanstadykray-coder/nova-build"
                            )
                        }
                        context.startActivity(Intent.createChooser(intent, strings.shareApp))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
