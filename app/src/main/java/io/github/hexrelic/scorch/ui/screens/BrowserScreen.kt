@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package io.github.hexrelic.scorch.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.Entry
import io.github.hexrelic.scorch.data.FileRepository
import io.github.hexrelic.scorch.data.Volume
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.FilePreview
import io.github.hexrelic.scorch.ui.components.IconBadge
import io.github.hexrelic.scorch.ui.components.PreviewDialog
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.StorageHealthCard
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.TextSniffer
import io.github.hexrelic.scorch.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BrowserScreen(
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenFreeSpace: () -> Unit,
    onShred: (List<String>) -> Unit,
    onCleanMetadata: (List<String>) -> Unit,
    onCycleSort: () -> Unit,
) {
    val context = LocalContext.current
    val volumes = remember { FileRepository.volumes(context) }
    val volumeRoots = remember(volumes) { volumes.map { it.root.absolutePath }.toSet() }

    var currentDir by remember { mutableStateOf<File?>(null) }
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf(setOf<String>()) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var hasAccess by remember { mutableStateOf(FileRepository.hasFullFileAccess()) }
    var previewing by remember { mutableStateOf<File?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(currentDir, settings.showHidden, settings.sortBy, settings.sortDescending, refreshTick) {
        val dir = currentDir
        if (dir == null) {
            entries = emptyList()
            return@LaunchedEffect
        }
        loading = true
        entries = withContext(Dispatchers.IO) {
            FileRepository.list(dir, settings.showHidden, settings.sortBy, settings.sortDescending)
        }
        loading = false
    }

    LaunchedEffect(refreshTick) { hasAccess = FileRepository.hasFullFileAccess() }

    fun navigateUp(): Boolean {
        val dir = currentDir ?: return false
        if (dir.absolutePath in volumeRoots) {
            currentDir = null
            return true
        }
        currentDir = dir.parentFile
        return true
    }

    BackHandler(enabled = selection.isNotEmpty() || currentDir != null) {
        when {
            selection.isNotEmpty() -> selection = emptySet()
            else -> navigateUp()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(settings.edgeSwipeBack && (selection.isNotEmpty() || currentDir != null)) {
                if (selection.isNotEmpty()) selection = emptySet() else navigateUp()
            },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (selection.isEmpty()) currentDir?.name ?: "Scorch" else "${selection.size} selected",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val path = currentDir?.absolutePath
                        if (path != null && selection.isEmpty()) {
                            Text(
                                path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (currentDir != null || selection.isNotEmpty()) {
                        IconButton(onClick = {
                            if (selection.isNotEmpty()) selection = emptySet() else navigateUp()
                        }) {
                            Icon(ScorchIcons.Back, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (currentDir != null) {
                        IconButton(onClick = {
                            selection = if (selection.size == entries.size) {
                                emptySet()
                            } else {
                                entries.map { it.file.absolutePath }.toSet()
                            }
                        }) { Icon(ScorchIcons.SelectAll, contentDescription = "Select all") }
                        IconButton(onClick = onCycleSort) {
                            Icon(ScorchIcons.Sort, contentDescription = "Sort")
                        }
                        IconButton(onClick = { refreshTick++ }) {
                            Icon(ScorchIcons.Refresh, contentDescription = "Refresh")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(ScorchIcons.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
        bottomBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(
                    count = selection.size,
                    onShred = { onShred(selection.toList()) },
                    onClean = { onCleanMetadata(selection.toList()) },
                    onClear = { selection = emptySet() },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!hasAccess) {
                Box(Modifier.padding(16.dp)) {
                    Banner(
                        icon = ScorchIcons.Warning,
                        title = "All files access is not granted",
                        body = "Scorch overwrites file contents in place. Without all files access " +
                            "Android only exposes copy-on-write document handles, and the " +
                            "original bytes would survive.",
                        action = {
                            Button(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}"),
                                    )
                                    runCatching { context.startActivity(intent) }
                                        .onFailure {
                                            context.startActivity(
                                                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                                            )
                                        }
                                }
                            }) { Text("Grant access") }
                        },
                    )
                }
            }

            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (currentDir == null) {
                VolumeList(
                    volumes = volumes,
                    onOpen = { currentDir = it },
                    onOpenFreeSpace = onOpenFreeSpace,
                    onOpenAbout = onOpenAbout,
                )
            } else if (entries.isEmpty() && !loading) {
                EmptyState()
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (settings.compactList) 2.dp else 6.dp),
                ) {
                    items(entries, key = { it.file.absolutePath }) { entry ->
                        EntryRow(
                            entry = entry,
                            compact = settings.compactList,
                            thumbnails = settings.showThumbnails,
                            selected = entry.file.absolutePath in selection,
                            selectionMode = selection.isNotEmpty(),
                            onClick = {
                                when {
                                    selection.isNotEmpty() -> selection = selection.toggle(entry.file.absolutePath)
                                    entry.isDirectory -> currentDir = entry.file
                                    else -> selection = setOf(entry.file.absolutePath)
                                }
                            },
                            onLongClick = { selection = selection.toggle(entry.file.absolutePath) },
                            onPreview = { previewing = entry.file },
                        )
                    }
                }
            }
        }
    }

    PreviewHost(previewing, onShred = onShred, onClose = { previewing = null })
}

@Composable
private fun PreviewHost(file: File?, onShred: (List<String>) -> Unit, onClose: () -> Unit) {
    if (file == null) return
    PreviewDialog(
        file = file,
        onShred = {
            onClose()
            onShred(listOf(file.absolutePath))
        },
        onDismiss = onClose,
    )
}

private fun Modifier.combinedClickableCompat(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = this.combinedClickable(onClick = onClick, onLongClick = onLongClick)

private fun Set<String>.toggle(value: String): Set<String> =
    if (value in this) this - value else this + value

@Composable
private fun VolumeList(
    volumes: List<Volume>,
    onOpen: (File) -> Unit,
    onOpenFreeSpace: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "Storage",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(volumes, key = { it.root.absolutePath }) { volume ->
            val free = remember(volume) { FileRepository.freeBytes(volume.root) }
            val total = remember(volume) { FileRepository.totalBytes(volume.root) }
            ScorchCard(onClick = { onOpen(volume.root) }) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBadge(ScorchIcons.Storage)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(volume.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${formatBytes(free)} free of ${formatBytes(total)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (total > 0) ((total - free).toFloat() / total.toFloat()) else 0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
        }
        item { StorageHealthCard() }
        item { Spacer(Modifier.height(10.dp)) }
        item {
            ScorchCard(onClick = onOpenFreeSpace, tonal = true) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(ScorchIcons.Flame, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Wipe free space", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Overwrite unallocated extents so previously deleted contents are gone",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            ScorchCard(onClick = onOpenAbout, tonal = true) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(ScorchIcons.Info, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("What overwriting can and cannot do", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Read this before trusting any file shredder on flash storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                ScorchIcons.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text("Nothing here", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EntryRow(
    entry: Entry,
    compact: Boolean,
    thumbnails: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPreview: () -> Unit,
) {
    // Tapping a file's icon opens the preview; tapping the rest of the row selects as before.
    val iconTap = Modifier.clickable(onClickLabel = "Preview", onClick = onPreview)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainer,
            )
            .combinedClickableCompat(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = { onClick() })
            Spacer(Modifier.width(2.dp))
            if (entry.isDirectory) {
                IconBadge(
                    icon = ScorchIcons.Folder,
                    tint = MaterialTheme.colorScheme.secondary,
                    size = if (compact) 28 else 34,
                )
            } else {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).then(iconTap)) {
                    FilePreview(
                        file = entry.file,
                        enabled = thumbnails,
                        sizeDp = if (compact) 28 else 34,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        } else {
            if (entry.isDirectory) {
                IconBadge(
                    icon = ScorchIcons.Folder,
                    tint = MaterialTheme.colorScheme.secondary,
                    size = if (compact) 32 else 38,
                )
            } else {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).then(iconTap)) {
                    FilePreview(
                        file = entry.file,
                        enabled = thumbnails,
                        sizeDp = if (compact) 32 else 38,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                // Hidden direction or zero width characters spelled out: see TextSniffer.
                TextSniffer.visibleName(entry.name),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (entry.isDirectory) {
                    "${entry.childCount} items  ·  ${formatDate(entry.modified)}"
                } else {
                    "${formatBytes(entry.size)}  ·  ${formatDate(entry.modified)}"
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Default,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (entry.isDirectory && !selectionMode) {
            Icon(
                ScorchIcons.Chevron,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onShred: () -> Unit,
    onClean: () -> Unit,
    onClear: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The activity draws edge to edge: keep the buttons above the navigation bar.
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onClear) { Icon(ScorchIcons.Close, contentDescription = "Clear") }
            OutlinedButton(onClick = onClean, modifier = Modifier.weight(1f)) {
                Icon(ScorchIcons.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Metadata")
            }
            Button(
                onClick = onShred,
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(ScorchIcons.Flame, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Shred $count")
            }
        }
    }
}

private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

private fun formatDate(millis: Long): String =
    if (millis <= 0) "unknown" else dateFormat.format(Date(millis))
