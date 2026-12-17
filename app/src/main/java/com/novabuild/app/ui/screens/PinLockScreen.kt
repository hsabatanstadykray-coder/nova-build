package com.novabuild.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.ui.components.GlowCard
import com.novabuild.app.ui.components.HexRocketLogo
import com.novabuild.app.ui.components.NeonButton
import com.novabuild.app.ui.components.NovaBackground
import com.novabuild.app.ui.theme.LocalNovaPalette
import kotlinx.coroutines.launch

@Composable
fun PinLockScreen(
    onVerifyPin: suspend (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val palette = LocalNovaPalette.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    NovaBackground {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            HexRocketLogo(size = 96.dp, animatePulse = true)
            Spacer(Modifier.height(16.dp))
            Text(strings.appName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.height(20.dp))

            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.appLock, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it
                            errorText = ""
                        },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText.isNotBlank()) {
                        Text(errorText, color = palette.error, fontSize = 12.sp)
                    }
                    NeonButton(
                        text = strings.confirm,
                        icon = Icons.Rounded.Lock,
                        enabled = pin.length >= 4,
                        onClick = {
                            scope.launch {
                                if (onVerifyPin(pin)) onUnlocked()
                                else errorText = "Incorrect PIN"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
