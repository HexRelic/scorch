package io.github.hexrelic.scorch.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.core.StorageHealth
import io.github.hexrelic.scorch.core.StorageHealth.Health
import io.github.hexrelic.scorch.core.StorageHealth.Verdict
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Reads sysfs the plain way; a denied or missing file is just null. */
private val sysfsReader = StorageHealth.Reader(
    read = { path -> runCatching { File(path).readText().take(256) }.getOrNull() },
    list = { path -> runCatching { File(path).list()?.toList() }.getOrNull() },
)

@Composable
fun StorageHealthCard() {
    val health by produceState<Health?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { sysfsReader.read() }.getOrNull() }
            ?: Health.Unavailable("Could not check the storage chip.")
    }
    val result = health ?: return

    val (title, body, accent) = when (result) {
        is Health.Unavailable -> Triple(
            "Storage wear: not readable",
            result.reason,
            MaterialTheme.colorScheme.outline,
        )
        is Health.Known -> {
            val facts = listOfNotNull(
                result.usedLabel?.let { "$it of its rated life used" },
                result.spare?.let { "spare blocks: ${it.label}" },
            ).joinToString(", ")
            when (result.verdict) {
                Verdict.HEALTHY -> Triple(
                    "Storage wear: healthy",
                    "${result.chip.label}, $facts.",
                    MaterialTheme.colorScheme.primary,
                )
                Verdict.WORN -> Triple(
                    "Storage wear: worn",
                    "${result.chip.label}, $facts. A worn chip has retired more blocks, and retired " +
                        "blocks keep old data no app can reach. Treat overwriting as less dependable " +
                        "here, keep the phone's encryption on, and back up what you need.",
                    MaterialTheme.colorScheme.tertiary,
                )
                Verdict.CRITICAL -> Triple(
                    "Storage wear: near the end of its life",
                    "${result.chip.label}, $facts. Overwriting is much less dependable on a chip this " +
                        "worn, and the chip may fail. Back up now. For sensitive data rely on the " +
                        "phone's encryption and a factory reset rather than on shredding.",
                    MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    ScorchCard(tonal = true) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            IconBadge(ScorchIcons.Health, tint = accent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
