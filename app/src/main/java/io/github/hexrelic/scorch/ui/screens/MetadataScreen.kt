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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import io.github.hexrelic.scorch.core.MetadataCleaner
import io.github.hexrelic.scorch.core.MetadataOutput
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.FilePreview
import io.github.hexrelic.scorch.ui.components.KeyValue
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MetadataScreen(
    paths: List<String>,
    settings: AppSettings,
    onClean: () -> Unit,
    onBack: () -> Unit,
) {
    var reports by remember { mutableStateOf<List<Pair<File, MetadataCleaner.Report>>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }

    LaunchedEffect(paths) {
        scanning = true
        reports = withContext(Dispatchers.IO) {
            val options = settings.toShredOptions()
            paths.map(::File).filter { it.isFile }.map { it to MetadataCleaner.inspect(it, options) }
        }
        scanning = false
    }

    val supported = reports.count { it.second.supported }
    val totalRemovable = reports.sumOf { it.second.bytesRemoved }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(settings.edgeSwipeBack, onBack),
        topBar = {
            TopAppBar(
                title = { Text("Clean metadata") },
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
                    icon = ScorchIcons.Image,
                    title = "Container level stripping",
                    body = "JPEG APP1 to APP15 and COM segments, and PNG text, time and eXIf " +
                        "chunks, are removed. The picture's orientation and the Adobe colour " +
                        "marker are kept, so it looks the same. Pixel data is copied byte for " +
                        "byte, so the image is not recompressed. " +
                        if (settings.metadataOutput == MetadataOutput.IN_PLACE) {
                            "The file is rewritten in place: same path, same inode, never " +
                                "renamed and never deleted. Surplus tail bytes are overwritten " +
                                "with random data before the file is truncated."
                        } else {
                            "The result is a new file next to the original, and the original " +
                                "is not changed in any way."
                        },
                    accent = MaterialTheme.colorScheme.secondary,
                )
            }

            if (scanning) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }

            item { SectionHeader("Findings") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("Files selected", paths.size.toString())
                        KeyValue("Supported containers", supported.toString())
                        KeyValue("Metadata bytes found", formatBytes(totalRemovable))
                        KeyValue(
                            "Output",
                            if (settings.metadataOutput == MetadataOutput.IN_PLACE) {
                                "rewrite the original in place"
                            } else {
                                "new file, name_clean.ext, original untouched"
                            },
                        )
                        KeyValue(
                            "Colour profiles",
                            if (settings.stripColourProfiles) "will be stripped" else "will be kept",
                        )
                        KeyValue(
                            "Filesystem timestamps",
                            when {
                                !settings.resetTimestamps -> "left alone"
                                settings.metadataOutput == MetadataOutput.IN_PLACE -> "original set to 1980-01-01"
                                else -> "copy set to 1980-01-01"
                            },
                        )
                    }
                }
            }

            for (entry in reports) {
                item(key = entry.first.absolutePath) {
                    ScorchCard {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilePreview(
                                    file = entry.first,
                                    enabled = settings.showThumbnails,
                                    sizeDp = 52,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    entry.first.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                entry.second.format,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (entry.second.findings.isEmpty()) {
                                Text(
                                    if (entry.second.supported) "no removable metadata found"
                                    else if (settings.metadataOutput == MetadataOutput.IN_PLACE) {
                                        "unsupported container, only the date can be reset"
                                    } else {
                                        "unsupported container, left as it is"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                entry.second.findings.forEach { finding ->
                                    Text(
                                        "- ${finding.label}  (${formatBytes(finding.bytes.toLong())})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(6.dp)) }
            item {
                Button(
                    onClick = onClean,
                    enabled = !scanning && supported > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Icon(ScorchIcons.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (settings.metadataOutput == MetadataOutput.IN_PLACE) {
                            "Rewrite originals without metadata"
                        } else {
                            "Write cleaned copies"
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
