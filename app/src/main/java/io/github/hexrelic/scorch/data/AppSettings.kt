package io.github.hexrelic.scorch.data

import io.github.hexrelic.scorch.core.MetadataOutput
import io.github.hexrelic.scorch.core.RandomSourceKind
import io.github.hexrelic.scorch.core.ShredMethod
import io.github.hexrelic.scorch.core.ShredOptions
import io.github.hexrelic.scorch.core.SortBy

enum class ThemeFamily(val label: String) {
    CATPPUCCIN("Catppuccin"),
    NORD("Nord"),
    STARFIELD("Starfield"),
    CLASSIC("Standard"),
    MATERIAL_YOU("Material You"),
}

enum class ThemeMode(val label: String) { SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark") }

data class AppSettings(
    // Appearance
    val themeFamily: ThemeFamily = ThemeFamily.CATPPUCCIN,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val compactList: Boolean = false,
    val showThumbnails: Boolean = true,
    val edgeSwipeBack: Boolean = true,
    val haptics: Boolean = true,
    val keepScreenOn: Boolean = true,

    // Security
    val lockOnLaunch: Boolean = true,
    val lockBeforeDestruction: Boolean = true,
    val allowDeviceCredential: Boolean = true,
    val autoLockSeconds: Int = 60,
    val blockScreenshots: Boolean = true,

    // Shredding
    val method: ShredMethod = ShredMethod.RANDOM2_ZERO,
    val randomSource: RandomSourceKind = RandomSourceKind.AES_CTR,
    val bufferKib: Int = 1024,
    val verifyAfterWrite: Boolean = true,
    val syncEachPass: Boolean = true,
    val renameRounds: Int = 3,
    val truncateBeforeDelete: Boolean = true,
    val resetTimestamps: Boolean = true,
    val removeEmptyDirs: Boolean = true,
    val followSymlinks: Boolean = false,
    val requireTypedConfirmation: Boolean = true,
    val dryRun: Boolean = false,

    // Free space
    val freeSpaceReserveMb: Int = 64,
    val freeSpaceChunkMb: Int = 256,
    val wipeDirectoryEntries: Boolean = true,
    val inodeSaturation: Boolean = false,
    val inodeTargetCount: Int = 20_000,

    // Metadata
    val metadataOutput: MetadataOutput = MetadataOutput.COPY_ALONGSIDE,
    val stripExif: Boolean = true,
    val stripColourProfiles: Boolean = false,
    val shredOriginalAfterClean: Boolean = true,

    // Browser
    val showHidden: Boolean = false,
    val sortBy: SortBy = SortBy.NAME,
    val sortDescending: Boolean = false,
) {
    fun toShredOptions(): ShredOptions = ShredOptions(
        method = method,
        randomSource = randomSource,
        bufferBytes = bufferKib * 1024,
        verifyAfterWrite = verifyAfterWrite,
        syncEachPass = syncEachPass,
        renameRounds = renameRounds,
        truncateBeforeDelete = truncateBeforeDelete,
        resetTimestamps = resetTimestamps,
        removeEmptyDirs = removeEmptyDirs,
        followSymlinks = followSymlinks,
        dryRun = dryRun,
        freeSpaceReserveMb = freeSpaceReserveMb,
        freeSpaceChunkMb = freeSpaceChunkMb,
        wipeDirectoryEntries = wipeDirectoryEntries,
        inodeSaturation = inodeSaturation,
        inodeTargetCount = inodeTargetCount,
        metadataOutput = metadataOutput,
        stripExif = stripExif,
        stripColourProfiles = stripColourProfiles,
        shredOriginalAfterClean = shredOriginalAfterClean,
    )
}
