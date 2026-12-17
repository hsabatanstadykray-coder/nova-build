package com.novabuild.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.OperationStatus
import com.novabuild.app.network.HttpClientProvider
import com.novabuild.app.ui.theme.LocalNovaPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

object AvatarMemoryCache {
    private val cache = mutableMapOf<String, Bitmap>()
    fun get(url: String): Bitmap? = synchronized(cache) { cache[url] }
    fun put(url: String, bmp: Bitmap) = synchronized(cache) {
        if (cache.size > 40) cache.clear()
        cache[url] = bmp
    }
}

@Composable
fun NetworkAvatar(
    url: String,
    fallbackLetter: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val palette = LocalNovaPalette.current
    var bitmap by remember(url) { mutableStateOf(AvatarMemoryCache.get(url)) }

    LaunchedEffect(url) {
        if (url.isNotBlank() && bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val req = Request.Builder().url(url).build()
                    HttpClientProvider.client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.bytes()?.let { bytes ->
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }
                        } else null
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (loaded != null) {
                AvatarMemoryCache.put(url, loaded)
                bitmap = loaded
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(palette.accent.copy(alpha = 0.2f))
            .border(1.5.dp, palette.accent.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = fallbackLetter.take(1).uppercase().ifBlank { "N" },
                color = palette.accent,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

@Composable
fun NovaBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalNovaPalette.current
    val accent = palette.accent
    val glowAlpha = if (palette.settings.glowEnabled) palette.settings.glowIntensity * 0.16f else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundDeep,
                        palette.backgroundMid,
                        palette.backgroundDeep
                    )
                )
            )
            .drawBehind {
                if (glowAlpha > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = glowAlpha), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.12f),
                            radius = size.width * 0.75f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.width * 0.75f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1E3A8A).copy(alpha = glowAlpha * 0.8f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.78f),
                            radius = size.width * 0.8f
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.78f),
                        radius = size.width * 0.8f
                    )
                }
            },
        content = content
    )
}

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalNovaPalette.current
    val settings = palette.settings
    val baseColor = borderColor ?: palette.accent
    val effectiveBorder = baseColor.copy(alpha = settings.borderOpacity.coerceIn(0.15f, 1f))
    val glowAlpha = if (settings.glowEnabled) (settings.glowIntensity * 0.24f).coerceIn(0f, 0.38f) else 0f
    val shadowDp = (settings.shadowStrength * 14f).dp

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = tween(120),
        label = "cardScale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = shadowDp,
                shape = shape,
                ambientColor = if (settings.glowEnabled) baseColor else Color.Black,
                spotColor = if (settings.glowEnabled) baseColor else Color.Black
            )
            .drawBehind {
                if (glowAlpha > 0f) {
                    val cr = cornerRadius.toPx()
                    drawRoundRect(
                        color = baseColor.copy(alpha = glowAlpha),
                        cornerRadius = CornerRadius(cr, cr),
                        style = Stroke(width = 6.dp.toPx())
                    )
                }
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.cardSurfaceElevated,
                        palette.cardSurface
                    )
                )
            )
            .border(BorderStroke(1.2.dp, effectiveBorder), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        content = content
    )
}

@Composable
fun NeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentOverride: Color? = null
) {
    val palette = LocalNovaPalette.current
    val settings = palette.settings
    val accent = accentOverride ?: palette.accent
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(100),
        label = "btnScale"
    )

    val lighter = Color(
        red = (accent.red + 0.16f).coerceAtMost(1f),
        green = (accent.green + 0.16f).coerceAtMost(1f),
        blue = (accent.blue + 0.08f).coerceAtMost(1f),
        alpha = 1f
    )
    val darker = Color(
        red = (accent.red * 0.72f).coerceIn(0f, 1f),
        green = (accent.green * 0.72f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.72f).coerceIn(0f, 1f),
        alpha = 1f
    )

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .scale(scale)
            .height(52.dp)
            .shadow(
                elevation = if (enabled && settings.glowEnabled) (settings.glowIntensity * 16f).dp else 2.dp,
                shape = shape,
                ambientColor = accent,
                spotColor = accent
            )
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(darker, accent, lighter))
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF475569)))
                }
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.28f else 0.1f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) Color(0xFF050812) else Color(0xFF94A3B8),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = if (enabled) Color(0xFF050812) else Color(0xFF94A3B8),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OutlineNeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    borderColor: Color? = null,
    enabled: Boolean = true
) {
    val palette = LocalNovaPalette.current
    val accent = borderColor ?: palette.accent
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        color = palette.cardSurface.copy(alpha = 0.85f),
        shape = shape,
        border = BorderStroke(1.2.dp, accent.copy(alpha = if (enabled) palette.settings.borderOpacity else 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = if (enabled) palette.textPrimary else palette.textSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HexRocketLogo(
    size: Dp = 96.dp,
    animatePulse: Boolean = true,
    accentOverride: Color? = null
) {
    val palette = LocalNovaPalette.current
    val accent = accentOverride ?: palette.accent
    val transition = rememberInfiniteTransition(label = "rocketGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val cx = center.x
            val cy = center.y
            val effectivePulse = if (animatePulse && palette.settings.glowEnabled) pulse else 0.7f

            if (palette.settings.glowEnabled) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f * effectivePulse), Color.Transparent),
                        center = center,
                        radius = r * 1.1f
                    ),
                    radius = r * 1.1f
                )
            }

            // Orbiting arc
            drawArc(
                color = accent.copy(alpha = 0.45f),
                startAngle = rotation,
                sweepAngle = 110f,
                useCenter = false,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Hexagon path
            val hexRadius = r * 0.74f
            val hexPath = Path()
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = cx + (hexRadius * cos(angle)).toFloat()
                val y = cy + (hexRadius * sin(angle)).toFloat()
                if (i == 0) hexPath.moveTo(x, y) else hexPath.lineTo(x, y)
            }
            hexPath.close()
            drawPath(hexPath, color = Color(0xFF0E1730))
            drawPath(
                hexPath,
                color = accent.copy(alpha = 0.95f),
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.RocketLaunch,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.44f)
        )
    }
}

@Composable
fun NovaTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    unreadNotifications: Int = 0,
    onNotificationsClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val palette = LocalNovaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.cardSurface)
                    .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.accent
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAction != null) {
            trailingAction()
            Spacer(Modifier.width(6.dp))
        }
        if (onNotificationsClick != null) {
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.cardSurface)
                    .border(1.dp, palette.accent.copy(alpha = 0.5f), CircleShape)
            ) {
                BadgedBox(
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(containerColor = palette.error) {
                                Text(
                                    text = unreadNotifications.coerceAtMost(99).toString(),
                                    fontSize = 10.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = palette.accent
                    )
                }
            }
        }
    }
}

enum class BottomNavTab { HOME, PROJECTS, NETLIFY, SETTINGS }

@Composable
fun NovaBottomBar(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val accent = palette.accent
    val items = listOf(
        Triple(BottomNavTab.HOME, strings.navHome, Icons.Rounded.Home),
        Triple(BottomNavTab.PROJECTS, strings.navProjects, Icons.Rounded.Folder),
        Triple(BottomNavTab.NETLIFY, strings.navNetlify, Icons.Rounded.CloudUpload),
        Triple(BottomNavTab.SETTINGS, strings.navSettings, Icons.Rounded.Settings)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (tab, label, icon) ->
                    val selected = tab == selectedTab
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) accent else palette.textSecondary,
                        label = "navTint"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1.0f,
                        label = "navScale"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(accent.copy(alpha = 0.14f))
                                        .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                } else Modifier
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = iconTint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: OperationStatus) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val (label, color) = when (status) {
        OperationStatus.SUCCESS -> strings.filterSuccess to palette.success
        OperationStatus.FAILED -> strings.filterFailed to palette.error
        OperationStatus.IN_PROGRESS -> strings.filterInProgress to palette.info
        OperationStatus.CANCELLED -> strings.cancel to palette.warning
        OperationStatus.IDLE -> "—" to palette.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun CircularProgressRing(
    progressPercent: Int,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val palette = LocalNovaPalette.current
    val accent = palette.accent
    val animatedSweep by animateFloatAsState(
        targetValue = (progressPercent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(450),
        label = "ringSweep"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = palette.cardSurfaceElevated,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(accent, Color(0xFF22C55E), accent)),
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.RocketLaunch,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$progressPercent%",
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            )
        }
    }
}

@Composable
fun ConfettiBurst(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "phase"
    )
    val colors = remember {
        listOf(Color(0xFFF59E0B), Color(0xFF22C55E), Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFFA855F7))
    }
    Canvas(modifier = modifier.fillMaxWidth().height(120.dp)) {
        for (i in 0 until 24) {
            val xFrac = ((i * 37) % 100) / 100f
            val yFrac = (((i * 23) % 100) / 100f + phase) % 1f
            drawCircle(
                color = colors[i % colors.size].copy(alpha = 0.7f * (1f - yFrac * 0.4f)),
                radius = (3 + (i % 4)).dp.toPx(),
                center = Offset(size.width * xFrac, size.height * yFrac)
            )
        }
    }
}

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.getDefault()).format(Date(millis))
    }

    fun formatDuration(startMillis: Long, endMillis: Long): String {
        val end = if (endMillis > 0L) endMillis else System.currentTimeMillis()
        val secs = ((end - startMillis) / 1000L).coerceAtLeast(0L)
        val mins = secs / 60L
        val rem = secs % 60L
        return if (mins > 0) "${mins}m ${rem}s" else "${rem}s"
    }
}
