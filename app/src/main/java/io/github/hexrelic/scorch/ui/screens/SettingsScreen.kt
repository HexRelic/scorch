@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.hexrelic.scorch.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.core.MetadataOutput
import io.github.hexrelic.scorch.core.RandomSourceKind
import io.github.hexrelic.scorch.core.ShredMethod
import io.github.hexrelic.scorch.core.SortBy
import io.github.hexrelic.scorch.BuildConfig
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.SettingsRepository
import io.github.hexrelic.scorch.data.ThemeFamily
import io.github.hexrelic.scorch.data.ThemeMode
import io.github.hexrelic.scorch.ui.components.ActionRow
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.components.SettingChoice
import io.github.hexrelic.scorch.ui.components.SettingSlider
import io.github.hexrelic.scorch.ui.components.SettingSwitch
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.formatBytes
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    repository: SettingsRepository,
    onOpenAbout: () -> Unit,
    onOpenLegal: (LegalDoc) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    fun edit(block: suspend SettingsRepository.() -> Unit) {
        scope.launch { repository.block() }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(settings.edgeSwipeBack, onBack),
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(ScorchIcons.Back, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = onOpenAbout) {
                        Icon(ScorchIcons.Info, contentDescription = "About")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            // ---------------------------------------------------------- appearance
            item { SectionHeader("Appearance") }
            item {
                SettingChoice(
                    title = "Theme",
                    current = settings.themeFamily,
                    options = ThemeFamily.entries.toList(),
                    label = { it.label },
                    description = {
                        when (it) {
                            ThemeFamily.CATPPUCCIN -> "Macchiato in dark, Latte in light"
                            ThemeFamily.NORD -> "Polar Night in dark, Snow Storm in light"
                            ThemeFamily.STARFIELD -> "Deep space navy with an amber accent"
                            ThemeFamily.CLASSIC -> "Neutral Material baseline"
                            ThemeFamily.MATERIAL_YOU -> "Wallpaper derived palette, Android 12 and later"
                        }
                    },
                    onSelect = { v -> edit { setThemeFamily(v) } },
                )
            }
            item {
                SettingChoice(
                    title = "Light or dark",
                    current = settings.themeMode,
                    options = ThemeMode.entries.toList(),
                    label = { it.label },
                    onSelect = { v -> edit { setThemeMode(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "True black",
                    subtitle = "Pin backgrounds to #000000 in dark mode. Saves power on OLED.",
                    checked = settings.amoledBlack,
                    onCheckedChange = { v -> edit { setAmoled(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Compact file rows",
                    subtitle = "Tighter list density for large directories",
                    checked = settings.compactList,
                    onCheckedChange = { v -> edit { setCompactList(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Show image previews",
                    subtitle = "Decode thumbnails in the file browser so you can see what you are " +
                        "about to destroy. Memory only, never cached to disk.",
                    checked = settings.showThumbnails,
                    onCheckedChange = { v -> edit { setShowThumbnails(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "In-app edge swipe to go back",
                    subtitle = "Fallback for three button navigation. The system gesture always works.",
                    checked = settings.edgeSwipeBack,
                    onCheckedChange = { v -> edit { setEdgeSwipe(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Haptics on destructive actions",
                    checked = settings.haptics,
                    onCheckedChange = { v -> edit { setHaptics(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Keep the screen on during jobs",
                    subtitle = "The job also holds a partial wake lock either way",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { v -> edit { setKeepScreenOn(v) } },
                )
            }

            // ---------------------------------------------------------- security
            item { SectionHeader("Security") }
            item {
                SettingSwitch(
                    title = "Require authentication at launch",
                    subtitle = "Biometric, or device credential if allowed below",
                    checked = settings.lockOnLaunch,
                    onCheckedChange = { v -> edit { setLockOnLaunch(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Re-authenticate before each job",
                    subtitle = "Prompt again immediately before anything is overwritten",
                    checked = settings.lockBeforeDestruction,
                    onCheckedChange = { v -> edit { setLockBeforeDestruction(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Allow PIN, pattern or password fallback",
                    subtitle = "Off means strong biometric only. If nothing usable is enrolled, the " +
                        "lock steps aside rather than locking you out.",
                    checked = settings.allowDeviceCredential,
                    onCheckedChange = { v -> edit { setAllowDeviceCredential(v) } },
                )
            }
            item {
                SettingSlider(
                    title = "Auto-lock after leaving the app",
                    valueLabel = if (settings.autoLockSeconds == 0) "immediately" else "${settings.autoLockSeconds}s",
                    value = settings.autoLockSeconds.toFloat(),
                    range = 0f..300f,
                    steps = 9,
                    onChange = { v -> edit { setAutoLockSeconds((v / 30f).roundToInt() * 30) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Block screenshots and recents preview",
                    subtitle = "Sets FLAG_SECURE on the window",
                    checked = settings.blockScreenshots,
                    onCheckedChange = { v -> edit { setBlockScreenshots(v) } },
                )
            }

            // ---------------------------------------------------------- shredding
            item { SectionHeader("Shredding") }
            item {
                SettingChoice(
                    title = "Default overwrite schedule",
                    current = settings.method,
                    options = ShredMethod.entries.toList(),
                    label = { it.label },
                    description = { it.summary },
                    onSelect = { v -> edit { setMethod(v) } },
                )
            }
            item {
                SettingChoice(
                    title = "Random source",
                    current = settings.randomSource,
                    options = RandomSourceKind.entries.toList(),
                    label = { it.label },
                    description = { it.summary },
                    onSelect = { v -> edit { setRandomSource(v) } },
                )
            }
            item {
                SettingSlider(
                    title = "Write buffer",
                    valueLabel = formatBytes(settings.bufferKib * 1024L),
                    value = settings.bufferKib.toFloat(),
                    range = 64f..8192f,
                    steps = 6,
                    onChange = { v ->
                        val snapped = listOf(64, 128, 256, 512, 1024, 2048, 4096, 8192)
                            .minByOrNull { kotlin.math.abs(it - v) } ?: 1024
                        edit { setBufferKib(snapped) }
                    },
                )
            }
            item {
                SettingSwitch(
                    title = "Verify every pass",
                    subtitle = "Re-read the extent and compare SHA-256. Doubles IO, catches " +
                        "silently failed writes.",
                    checked = settings.verifyAfterWrite,
                    onCheckedChange = { v -> edit { setVerify(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "fsync after every pass",
                    subtitle = "Stops the kernel coalescing passes in page cache. Leave on.",
                    checked = settings.syncEachPass,
                    onCheckedChange = { v -> edit { setSyncEachPass(v) } },
                )
            }
            item {
                SettingSlider(
                    title = "Rename rounds before unlink",
                    valueLabel = settings.renameRounds.toString(),
                    value = settings.renameRounds.toFloat(),
                    range = 0f..8f,
                    steps = 7,
                    onChange = { v -> edit { setRenameRounds(v.roundToInt()) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Truncate to zero before unlink",
                    checked = settings.truncateBeforeDelete,
                    onCheckedChange = { v -> edit { setTruncate(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Normalise timestamps",
                    subtitle = "Set mtime to 1980-01-01 so the directory entry carries no history",
                    checked = settings.resetTimestamps,
                    onCheckedChange = { v -> edit { setResetTimestamps(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Remove emptied directories",
                    checked = settings.removeEmptyDirs,
                    onCheckedChange = { v -> edit { setRemoveEmptyDirs(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Follow symlinks",
                    subtitle = "Off by default: following a link out of the selected tree is " +
                        "almost never what you want with a destructive tool.",
                    checked = settings.followSymlinks,
                    onCheckedChange = { v -> edit { setFollowSymlinks(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Require typed confirmation",
                    subtitle = "Type SHRED before the button arms",
                    checked = settings.requireTypedConfirmation,
                    onCheckedChange = { v -> edit { setTypedConfirm(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Dry run",
                    subtitle = "Walk the whole pipeline and report timings without writing or " +
                        "unlinking anything. Use this to sanity check a selection.",
                    checked = settings.dryRun,
                    onCheckedChange = { v -> edit { setDryRun(v) } },
                )
            }

            // ---------------------------------------------------------- free space
            item { SectionHeader("Free space wiping") }
            item {
                SettingSlider(
                    title = "Headroom to leave free",
                    valueLabel = "${settings.freeSpaceReserveMb} MiB",
                    value = settings.freeSpaceReserveMb.toFloat(),
                    range = 16f..1024f,
                    steps = 15,
                    onChange = { v -> edit { setFreeReserveMb((v / 16f).roundToInt() * 16) } },
                )
            }
            item {
                SettingSlider(
                    title = "Fill file size",
                    valueLabel = "${settings.freeSpaceChunkMb} MiB",
                    value = settings.freeSpaceChunkMb.toFloat(),
                    range = 64f..1024f,
                    steps = 14,
                    onChange = { v -> edit { setFreeChunkMb((v / 64f).roundToInt() * 64) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Scrub directory entries",
                    subtitle = "Rename every scratch file to a random name before unlinking so the " +
                        "directory blocks carry no distinguishing text",
                    checked = settings.wipeDirectoryEntries,
                    onCheckedChange = { v -> edit { setWipeDirEntries(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Inode table saturation",
                    subtitle = "Create many empty files to force reuse of freed inodes. Best " +
                        "effort, meaningful mostly on ext4, slow.",
                    checked = settings.inodeSaturation,
                    onCheckedChange = { v -> edit { setInodeSaturation(v) } },
                )
            }
            item {
                SettingSlider(
                    title = "Inode saturation target",
                    valueLabel = settings.inodeTargetCount.toString(),
                    value = settings.inodeTargetCount.toFloat(),
                    range = 1000f..200000f,
                    steps = 19,
                    onChange = { v -> edit { setInodeCount((v / 1000f).roundToInt() * 1000) } },
                )
            }

            // ---------------------------------------------------------- metadata
            item { SectionHeader("Metadata cleaning") }
            item {
                SettingChoice(
                    title = "Where to write the result",
                    current = settings.metadataOutput,
                    options = MetadataOutput.entries.toList(),
                    label = { it.label },
                    description = { it.summary },
                    onSelect = { v -> edit { setMetadataOutput(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Strip EXIF, XMP and IPTC",
                    checked = settings.stripExif,
                    onCheckedChange = { v -> edit { setStripExif(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Strip ICC colour profiles",
                    subtitle = "Off by default: removing the profile changes how the image renders",
                    checked = settings.stripColourProfiles,
                    onCheckedChange = { v -> edit { setStripIcc(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Shred the original after cleaning",
                    subtitle = "In place mode: destroy the temporary staging copy with one random " +
                        "pass instead of a plain delete. Copy mode never touches the original.",
                    checked = settings.shredOriginalAfterClean,
                    onCheckedChange = { v -> edit { setShredOriginal(v) } },
                )
            }

            // ---------------------------------------------------------- browser
            item { SectionHeader("File browser") }
            item {
                SettingSwitch(
                    title = "Show hidden entries",
                    checked = settings.showHidden,
                    onCheckedChange = { v -> edit { setShowHidden(v) } },
                )
            }
            item {
                SettingChoice(
                    title = "Sort by",
                    current = settings.sortBy,
                    options = SortBy.entries.toList(),
                    label = { it.label },
                    onSelect = { v -> edit { setSortBy(v) } },
                )
            }
            item {
                SettingSwitch(
                    title = "Descending order",
                    checked = settings.sortDescending,
                    onCheckedChange = { v -> edit { setSortDescending(v) } },
                )
            }

            // ---------------------------------------------------------- reset
            item { SectionHeader("Maintenance") }
            item { HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Reset all settings to defaults") }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Scorch stores this settings file and, only after a crash, the crash " +
                            "report shown on the next launch. No history, no index of what was destroyed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ---------------------------------------------------------- legal
            item { SectionHeader("Legal") }
            val legal = listOf(
                Triple(LegalDoc.PRIVACY, ScorchIcons.Shield, "No data leaves your phone. GDPR information and your rights"),
                Triple(LegalDoc.TERMS, ScorchIcons.Document, "Your responsibilities, warranty and liability"),
                Triple(LegalDoc.NOTICE, ScorchIcons.Info, "Who publishes Scorch and how to reach them"),
                Triple(LegalDoc.LICENSE, ScorchIcons.Book, "GNU General Public License v3.0 or later"),
                Triple(LegalDoc.OPEN_SOURCE, ScorchIcons.Code, "The libraries and palettes Scorch is built with"),
            )
            legal.forEach { (doc, icon, subtitle) ->
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        ActionRow(icon = icon, title = doc.title, subtitle = subtitle, onClick = { onOpenLegal(doc) })
                    }
                }
            }
            item {
                Text(
                    "Scorch ${BuildConfig.VERSION_NAME}. Copyright © 2026 HexRelic. Free software " +
                        "under the GPL 3.0 or later, with ABSOLUTELY NO WARRANTY. You may " +
                        "redistribute it under the terms of that license.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset settings") },
            text = { Text("Every option returns to its default value. Nothing on disk is touched.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    edit { resetAll() }
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }
}
