package com.novabuild.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.ui.components.HexRocketLogo
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.theme.LocalNovaPalette
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current

    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.84f) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(550))
        scale.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        progress.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        delay(200)
        onFinished()
    }

    NovaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .alpha(alpha.value)
                .scale(scale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            HexRocketLogo(size = 136.dp, animatePulse = true)
            Spacer(Modifier.height(26.dp))
            Text(
                text = strings.appName,
                color = palette.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 32.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.tagline,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = strings.splashSubtitle,
                color = palette.textSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(42.dp))
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = palette.accent,
                trackColor = palette.cardSurfaceElevated
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.loading,
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}
