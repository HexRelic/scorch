package io.github.hexrelic.scorch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.security.BiometricGate
import io.github.hexrelic.scorch.ui.components.IconBadge
import io.github.hexrelic.scorch.ui.icons.ScorchIcons

@Composable
fun UnlockScreen(
    availability: BiometricGate.Availability,
    lastError: String?,
    allowCredential: Boolean,
    onAuthenticate: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                IconBadge(ScorchIcons.Flame, tint = MaterialTheme.colorScheme.primary, size = 88)
                Spacer(Modifier.height(24.dp))
                Text("Scorch", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Every action in this app is irreversible. Authenticate to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))

                when (availability) {
                    BiometricGate.Availability.AVAILABLE,
                    BiometricGate.Availability.UNKNOWN,
                    -> {
                        Button(
                            onClick = onAuthenticate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            Icon(
                                ScorchIcons.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.size(10.dp))
                            Text("Unlock")
                        }
                    }

                    BiometricGate.Availability.NOT_ENROLLED -> UnlockNotice(
                        if (allowCredential) {
                            "No biometric or device credential is enrolled. Set a screen lock in " +
                                "Android settings, or turn off the launch lock from another device."
                        } else {
                            "No biometric is enrolled and credential fallback is disabled. Enrol a " +
                                "fingerprint or face, or re-enable the fallback."
                        },
                    )

                    BiometricGate.Availability.NO_HARDWARE -> UnlockNotice(
                        "This device reports no usable biometric hardware. Enable PIN, pattern or " +
                            "password fallback in Settings to use the launch lock.",
                    )

                    BiometricGate.Availability.TEMPORARILY_UNAVAILABLE -> UnlockNotice(
                        "Authentication is temporarily unavailable, usually after too many failed " +
                            "attempts. Try again shortly.",
                    )
                }

                if (lastError != null) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onAuthenticate) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
private fun UnlockNotice(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
