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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.core.ShredMethod
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.FileRepository
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.FileKindBadge
import io.github.hexrelic.scorch.ui.components.IconBadge
import io.github.hexrelic.scorch.ui.components.KeyValue
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.TextSniffer
import io.github.hexrelic.scorch.util.formatBytes
import io.github.hexrelic.scorch.util.formatEta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Last stop before anything irreversible happens. Shows what will be destroyed, how much work
 * that is, and a throughput based estimate. The estimate is deliberately conservative: it uses
 * a floor of 12 MiB/s until the job produces a real measurement.
 */
@Composable
fun ConfirmScreen(
    paths: List<String>,
    settings: AppSettings,
    notice: String? = null,
    onMethodChange: (ShredMethod) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    var totalBytes by remember { mutableStateOf(0L) }
    var totalFiles by remember { mutableStateOf(0) }
    var measuring by remember { mutableStateOf(true) }
    var typed by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    LaunchedEffect(paths) {
        measuring = true
        val result = withContext(Dispatchers.IO) {
            var bytes = 0L
            var count = 0
            paths.map(::File).forEach { f ->
                val (b, c) = FileRepository.measure(f)
                bytes += b
                count += c
            }
            bytes to count
        }
        totalBytes = result.first
        totalFiles = result.second
        measuring = false
    }

    val options = settings.toShredOptions()
    val workBytes = totalBytes * options.workFactorPerByte
    val estimateSeconds = workBytes / ASSUMED_FLOOR_RATE
    val confirmationSatisfied = !settings.requireTypedConfirmation || typed.trim().equals(PHRASE, true)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(settings.edgeSwipeBack, onBack),
        topBar = {
            TopAppBar(
                title = { Text("Confirm destruction") },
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
                    icon = ScorchIcons.Warning,
                    title = if (settings.dryRun) "Dry run is enabled" else "This cannot be undone",
                    body = if (settings.dryRun) {
                        "No bytes will be written and nothing will be unlinked. Turn dry run off " +
                            "in Settings to perform real destruction."
                    } else {
                        "Selected files will be overwritten and unlinked. There is no recycle bin, " +
                            "no undo, and no recovery path."
                    },
                    accent = if (settings.dryRun) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.error,
                )
            }

            if (notice != null) {
                item {
                    Banner(
                        icon = ScorchIcons.Info,
                        title = "From another app",
                        body = notice,
                        accent = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            item { SectionHeader("Target") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("Selected entries", paths.size.toString())
                        KeyValue("Files to overwrite", if (measuring) "counting" else totalFiles.toString())
                        KeyValue("Payload", if (measuring) "measuring" else formatBytes(totalBytes))
                        KeyValue(
                            "Bytes written including verification",
                            if (measuring) "measuring" else formatBytes(workBytes),
                        )
                        KeyValue(
                            "Rough time at ${formatBytes(ASSUMED_FLOOR_RATE.toLong())}/s",
                            if (measuring) "measuring" else formatEta(estimateSeconds),
                        )
                    }
                }
            }

            item {
                ScorchCard {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        paths.take(8).forEach { p ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val f = File(p)
                                if (f.isDirectory) {
                                    IconBadge(ScorchIcons.Folder, tint = MaterialTheme.colorScheme.secondary, size = 30)
                                } else {
                                    FileKindBadge(f.name, size = 30)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        TextSniffer.visibleName(f.name),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    // The folder too: names alone don't tell two copies apart.
                                    Text(
                                        f.parent ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (paths.size > 8) {
                            Text(
                                "and ${paths.size - 8} more",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            item { SectionHeader("Overwrite schedule") }
            item {
                ScorchCard {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        val shown = if (showAdvanced) {
                            ShredMethod.primary + ShredMethod.advanced
                        } else {
                            ShredMethod.primary
                        }
                        shown.forEach { method ->
                            MethodRow(
                                method = method,
                                selected = method == settings.method,
                                onSelect = { onMethodChange(method) },
                            )
                        }
                        if (!showAdvanced) {
                            Text(
                                "Show advanced schedules",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = false, onClick = { showAdvanced = true })
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }

            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("Random source", settings.randomSource.label)
                        KeyValue("Verify each pass", if (settings.verifyAfterWrite) "yes" else "no")
                        KeyValue("fsync each pass", if (settings.syncEachPass) "yes" else "no")
                        KeyValue("Rename rounds before unlink", settings.renameRounds.toString())
                        KeyValue("Buffer", formatBytes(settings.bufferKib * 1024L))
                    }
                }
            }

            if (settings.requireTypedConfirmation) {
                item { SectionHeader("Confirmation") }
                item {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        singleLine = true,
                        label = { Text("Type $PHRASE to arm") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item { Spacer(Modifier.height(6.dp)) }
            item {
                Button(
                    onClick = onConfirm,
                    enabled = confirmationSatisfied && !measuring,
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
                    Text(if (settings.dryRun) "Run simulation" else "Shred permanently")
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun MethodRow(method: ShredMethod, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(method.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                method.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "${method.passCount}x",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private const val PHRASE = "SHRED"
private const val ASSUMED_FLOOR_RATE = 12.0 * 1024 * 1024
