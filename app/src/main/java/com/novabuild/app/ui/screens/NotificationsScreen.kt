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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.AppNotification
import com.novabuild.app.model.NotificationCategory
import com.novabuild.app.ui.components.FormatUtils
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.components.OutlineNeonButton
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(title = strings.notificationsTitle, showBack = true, onBack = onBack)

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineNeonButton(
                        text = strings.markAllRead,
                        icon = Icons.Rounded.DoneAll,
                        onClick = onMarkAllRead,
                        modifier = Modifier.weight(1f)
                    )
                    OutlineNeonButton(
                        text = strings.clearAll,
                        icon = Icons.Rounded.DeleteSweep,
                        borderColor = palette.error,
                        onClick = onClearAll,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))

                if (notifications.isEmpty()) {
                    GlowCard(modifier = Modifier.fillMaxWidth()) {
                        Text(strings.emptyState, color = palette.textSecondary, modifier = Modifier.padding(18.dp))
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            val (icon, tint) = when (notif.category) {
                                NotificationCategory.BUILD_SUCCESS,
                                NotificationCategory.APK_READY,
                                NotificationCategory.NETLIFY_SUCCESS -> Icons.Rounded.CheckCircle to palette.success
                                NotificationCategory.BUILD_FAILED,
                                NotificationCategory.NETLIFY_FAILED,
                                NotificationCategory.TOKEN_EXPIRED -> Icons.Rounded.Error to palette.error
                                NotificationCategory.INSUFFICIENT_PERMS -> Icons.Rounded.Warning to palette.warning
                                NotificationCategory.BUILD_STARTED -> Icons.Rounded.NotificationsActive to palette.info
                            }
                            GlowCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = if (!notif.isRead) tint else palette.textSecondary.copy(alpha = 0.25f),
                                onClick = { onNotificationClick(notif) }
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, contentDescription = null, tint = tint)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(notif.title, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(notif.message, color = palette.textSecondary, fontSize = 12.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(FormatUtils.formatDateTime(notif.timestamp), color = palette.textSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
