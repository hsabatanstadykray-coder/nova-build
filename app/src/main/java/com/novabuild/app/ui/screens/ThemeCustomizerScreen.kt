package com.novabuild.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.model.BorderPreset
import com.novabuild.app.model.ThemeSettings
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.HexRocketLogo
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.components.NovaTopBar
import com.novabuild.app.ui.theme.LocalNovaPalette

@Composable
fun ThemeCustomizerScreen(
    currentSettings: ThemeSettings,
    onBack: () -> Unit,
    onUpdateSettings: (ThemeSettings) -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    var draft by remember(currentSettings) { mutableStateOf(currentSettings) }
    val activeColor = draft.activeAccentColor

    var hue by remember { mutableFloatStateOf(40f) }
    var sat by remember { mutableFloatStateOf(0.9f) }
    var value by remember { mutableFloatStateOf(0.95f) }

    fun applyAndAutoSave(updated: ThemeSettings) {
        draft = updated
        onUpdateSettings(updated)
    }

    NovaBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            NovaTopBar(title = strings.themeCustomizerTitle, showBack = true, onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live Preview Card
                Text(strings.livePreview, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                GlowCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = activeColor,
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HexRocketLogo(size = 82.dp, animatePulse = true, accentOverride = activeColor)
                        Spacer(Modifier.height(10.dp))
                        Text(strings.appName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(strings.tagline, color = activeColor, fontSize = 12.sp)
                    }
                }

                // Preset Color Swatches (all 10 options)
                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = activeColor) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(strings.borderColorTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        val rows = BorderPreset.entries.chunked(5)
                        rows.forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                rowPresets.forEach { preset ->
                                    val swatchColor = preset.toColor(draft.customColorArgb)
                                    val selected = draft.borderPreset == preset
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable {
                                            applyAndAutoSave(draft.copy(borderPreset = preset))
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                            } else if (preset == BorderPreset.CUSTOM) {
                                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (preset == BorderPreset.CUSTOM) strings.customColor else preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                            color = if (selected) activeColor else palette.textSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Custom Color Picker
                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = activeColor) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.customColor, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        // Interactive Hue Bar
                        val hueColors = remember {
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(hueColors))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, _ ->
                                        val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                                        hue = frac * 360f
                                        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
                                        applyAndAutoSave(draft.copy(borderPreset = BorderPreset.CUSTOM, customColorArgb = argb.toLong() and 0xFFFFFFFFL))
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val x = (hue / 360f) * size.width
                                drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(x, size.height / 2f))
                            }
                        }

                        Text("Saturation & Brightness", color = palette.textSecondary, fontSize = 12.sp)
                        Slider(
                            value = sat,
                            onValueChange = {
                                sat = it
                                val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
                                applyAndAutoSave(draft.copy(borderPreset = BorderPreset.CUSTOM, customColorArgb = argb.toLong() and 0xFFFFFFFFL))
                            },
                            colors = SliderDefaults.colors(thumbColor = activeColor, activeTrackColor = activeColor)
                        )
                        Slider(
                            value = value,
                            onValueChange = {
                                value = it
                                val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
                                applyAndAutoSave(draft.copy(borderPreset = BorderPreset.CUSTOM, customColorArgb = argb.toLong() and 0xFFFFFFFFL))
                            },
                            valueRange = 0.3f..1f,
                            colors = SliderDefaults.colors(thumbColor = activeColor, activeTrackColor = activeColor)
                        )
                    }
                }

                // Glow, Border Opacity, Shadow Controls
                GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = activeColor) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.enableGlow, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Switch(
                                checked = draft.glowEnabled,
                                onCheckedChange = { applyAndAutoSave(draft.copy(glowEnabled = it)) }
                            )
                        }

                        LabeledSlider(
                            label = "${strings.glowIntensity} (${(draft.glowIntensity * 100).toInt()}%)",
                            value = draft.glowIntensity,
                            accent = activeColor,
                            onChange = { applyAndAutoSave(draft.copy(glowIntensity = it)) }
                        )
                        LabeledSlider(
                            label = "${strings.borderOpacity} (${(draft.borderOpacity * 100).toInt()}%)",
                            value = draft.borderOpacity,
                            valueRange = 0.2f..1f,
                            accent = activeColor,
                            onChange = { applyAndAutoSave(draft.copy(borderOpacity = it)) }
                        )
                        LabeledSlider(
                            label = "${strings.shadowStrength} (${(draft.shadowStrength * 100).toInt()}%)",
                            value = draft.shadowStrength,
                            accent = activeColor,
                            onChange = { applyAndAutoSave(draft.copy(shadowStrength = it)) }
                        )
                    }
                }

                NeonButton(
                    text = strings.saveChanges,
                    accentOverride = activeColor,
                    onClick = {
                        onUpdateSettings(draft)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    accent: Color,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit
) {
    val palette = LocalNovaPalette.current
    Column {
        Text(label, color = palette.textSecondary, fontSize = 12.sp)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}
