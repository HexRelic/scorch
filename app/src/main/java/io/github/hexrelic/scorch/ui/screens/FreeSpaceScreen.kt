@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.hexrelic.scorch.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.FileRepository
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.KeyValue
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.formatBytes
import io.github.hexrelic.scorch.util.formatEta

@Composable
fun FreeSpaceScreen(
    settings: AppSettings,
    onStart: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val volumes = remember { FileRepository.volumes(context) }
    var selected by remember { mutableStateOf(volumes.firstOrNull()?.root?.absolutePath.orEmpty()) }

    val free = remember(selected) {
        volumes.firstOrNull { it.root.absolutePath == selected }
            ?.let { FileRepository.freeBytes(it.root) } ?: 0L
    }
    val reserve = settings.freeSpaceReserveMb * 1024L * 1024L
    val toWrite = (free - reserve).coerceAtLeast(0L)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(settings.edgeSwipeBack, onBack),
        topBar = {
            TopAppBar(
                title = { Text("Wipe free space") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(ScorchIcons.Back, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Banner(
                    icon = ScorchIcons.Info,
                    title = "What this actually does",
                    body = "Scorch fills the unallocated extents of the chosen volume with data, " +
                        "then releases them. That overwrites contents of files deleted normally " +
                        "by other apps. It does not touch the filesystem journal, the inode " +
                        "table itself, or blocks the flash translation layer has retired. " +
                        "Expect the device to be unusable for other writes while this runs.",
                    accent = MaterialTheme.colorScheme.secondary,
                )
            }

            item { SectionHeader("Volume") }
            item {
                ScorchCard {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        volumes.forEach { volume ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = volume.root.absolutePath == selected,
                                        onClick = { selected = volume.root.absolutePath },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = volume.root.absolutePath == selected,
                                    onClick = null,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(volume.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${formatBytes(FileRepository.freeBytes(volume.root))} free  ·  " +
                                            volume.root.absolutePath,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("Plan") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("Free now", formatBytes(free))
                        KeyValue("Headroom kept back", formatBytes(reserve))
                        KeyValue("Approximate bytes to write", formatBytes(toWrite))
                        KeyValue("Fill file size", "${settings.freeSpaceChunkMb} MiB")
                        KeyValue(
                            "Pattern",
                            if (settings.method.name == "ZERO_1") "zero fill" else "cryptographic random",
                        )
                        KeyValue(
                            "Directory entry scrub",
                            if (settings.wipeDirectoryEntries) "enabled" else "disabled",
                        )
                        KeyValue(
                            "Inode saturation",
                            if (settings.inodeSaturation) "${settings.inodeTargetCount} entries" else "disabled",
                        )
                        KeyValue("Rough time at 12 MiB/s", formatEta(toWrite / (12.0 * 1024 * 1024)))
                    }
                }
            }

            item { Spacer(Modifier.height(6.dp)) }
            item {
                Button(
                    onClick = { onStart(selected) },
                    enabled = selected.isNotEmpty() && toWrite > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Icon(ScorchIcons.Flame, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Start free space wipe")
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
