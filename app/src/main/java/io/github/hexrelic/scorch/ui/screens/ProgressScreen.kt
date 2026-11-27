@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.hexrelic.scorch.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.core.JobState
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.IconBadge
import io.github.hexrelic.scorch.ui.components.KeyValue
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.formatBytes
import io.github.hexrelic.scorch.util.formatDuration
import io.github.hexrelic.scorch.util.formatEta
import io.github.hexrelic.scorch.util.formatRate
import io.github.hexrelic.scorch.util.percent

@Composable
fun ProgressScreen(
    state: JobState,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    BackHandler(enabled = state is JobState.Running) { /* block accidental exit mid-job */ }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (state) {
                            is JobState.Running -> state.kind.label
                            is JobState.Finished -> if (state.cancelled) "Cancelled" else "Complete"
                            JobState.Idle -> "Idle"
                        },
                    )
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
            when (state) {
                is JobState.Running -> {
                    item { RunningCard(state) }
                    item { SectionHeader("Detail") }
                    item {
                        ScorchCard {
                            Column(Modifier.padding(16.dp)) {
                                KeyValue("Item", "${state.itemIndex} of ${state.itemCount}")
                                KeyValue(
                                    "Pass",
                                    if (state.passCount == 0) "-"
                                    else "${state.passIndex} of ${state.passCount}  (${state.passLabel})",
                                )
                                KeyValue("Phase", if (state.verifying) "verifying readback" else "writing")
                                KeyValue("Written", formatBytes(state.bytesDone))
                                KeyValue("Total to write", formatBytes(state.bytesTotal))
                                KeyValue("Throughput", formatRate(state.bytesPerSecond))
                                KeyValue("Elapsed", formatDuration(System.currentTimeMillis() - state.startedAt))
                                KeyValue("Remaining", formatEta(state.etaSeconds))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Icon(ScorchIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Stop after current block")
                        }
                    }
                    item {
                        Text(
                            "Cancelling stops before the next block is written. Files already " +
                                "overwritten stay overwritten; a file interrupted mid-pass is left " +
                                "partially overwritten and is not unlinked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is JobState.Finished -> {
                    item { FinishedCard(state) }
                    if (state.producedPaths.isNotEmpty()) {
                        item { SectionHeader("Files written") }
                        item {
                            ScorchCard {
                                Column(Modifier.padding(16.dp)) {
                                    state.producedPaths.take(20).forEach {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.padding(vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.notes.isNotEmpty()) {
                        item { SectionHeader("Operation log") }
                        item {
                            ScorchCard {
                                Column(Modifier.padding(16.dp)) {
                                    state.notes.take(120).forEach {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.errors.isNotEmpty()) {
                        item { SectionHeader("Failures") }
                        item {
                            ScorchCard {
                                Column(Modifier.padding(16.dp)) {
                                    state.errors.take(30).forEach {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(vertical = 3.dp),
                                        )
                                    }
                                    if (state.errors.size > 30) {
                                        Text(
                                            "and ${state.errors.size - 30} more",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                    item {
                        Button(
                            onClick = onDone,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) { Text("Back to files") }
                    }
                }

                JobState.Idle -> {
                    item {
                        Banner(
                            icon = ScorchIcons.Info,
                            title = "Nothing running",
                            body = "No destruction job is active.",
                            accent = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    item {
                        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                            Text("Back to files")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun RunningCard(state: JobState.Running) {
    val fraction = percent(state.bytesDone, state.bytesTotal)
    ScorchCard(tonal = true) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(ScorchIcons.Flame, tint = MaterialTheme.colorScheme.error, size = 46)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.kind.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        state.currentItem.ifBlank { "preparing" },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (state.indeterminate) "--" else "${(fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth()) {
                if (state.indeterminate) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${formatBytes(state.bytesDone)} / ${formatBytes(state.bytesTotal)}",
                    style = MaterialTheme.typography.labelSmall,
                )
                Text(formatRate(state.bytesPerSecond), style = MaterialTheme.typography.labelSmall)
                Text("${formatEta(state.etaSeconds)} left", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun FinishedCard(state: JobState.Finished) {
    val ok = state.itemsFailed == 0 && !state.cancelled
    ScorchCard(tonal = true) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    icon = if (ok) ScorchIcons.Check else ScorchIcons.Warning,
                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    size = 46,
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        when {
                            state.cancelled -> "Stopped early"
                            state.itemsFailed > 0 -> "Finished with failures"
                            else -> "Finished"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        state.kind.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            KeyValue("Items processed", state.itemsProcessed.toString())
            KeyValue("Items failed", state.itemsFailed.toString())
            KeyValue("Bytes written", formatBytes(state.bytesWritten))
            KeyValue("Elapsed", formatDuration(state.elapsedMillis))
            KeyValue(
                "Average throughput",
                if (state.elapsedMillis > 0) {
                    formatRate(state.bytesWritten * 1000.0 / state.elapsedMillis)
                } else {
                    "--"
                },
            )
        }
    }
}
