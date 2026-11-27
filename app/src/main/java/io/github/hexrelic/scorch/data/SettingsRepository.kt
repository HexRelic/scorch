package io.github.hexrelic.scorch.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.hexrelic.scorch.core.MetadataOutput
import io.github.hexrelic.scorch.core.RandomSourceKind
import io.github.hexrelic.scorch.core.ShredMethod
import io.github.hexrelic.scorch.core.SortBy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("scorch-settings")

private object K {
    val themeFamily = stringPreferencesKey("theme_family")
    val themeMode = stringPreferencesKey("theme_mode")
    val amoled = booleanPreferencesKey("amoled")
    val compactList = booleanPreferencesKey("compact_list")
    val showThumbnails = booleanPreferencesKey("show_thumbnails")
    val edgeSwipe = booleanPreferencesKey("edge_swipe")
    val haptics = booleanPreferencesKey("haptics")
    val keepScreenOn = booleanPreferencesKey("keep_screen_on")

    val lockOnLaunch = booleanPreferencesKey("lock_on_launch")
    val lockBeforeDestruction = booleanPreferencesKey("lock_before_destruction")
    val allowCredential = booleanPreferencesKey("allow_credential")
    val autoLockSeconds = intPreferencesKey("auto_lock_seconds")
    val blockScreenshots = booleanPreferencesKey("block_screenshots")

    val method = stringPreferencesKey("method")
    val randomSource = stringPreferencesKey("random_source")
    val bufferKib = intPreferencesKey("buffer_kib")
    val verify = booleanPreferencesKey("verify")
    val syncEachPass = booleanPreferencesKey("sync_each_pass")
    val renameRounds = intPreferencesKey("rename_rounds")
    val truncate = booleanPreferencesKey("truncate")
    val resetTimestamps = booleanPreferencesKey("reset_timestamps")
    val removeEmptyDirs = booleanPreferencesKey("remove_empty_dirs")
    val followSymlinks = booleanPreferencesKey("follow_symlinks")
    val typedConfirm = booleanPreferencesKey("typed_confirm")
    val dryRun = booleanPreferencesKey("dry_run")

    val freeReserveMb = intPreferencesKey("free_reserve_mb")
    val freeChunkMb = intPreferencesKey("free_chunk_mb")
    val wipeDirEntries = booleanPreferencesKey("wipe_dir_entries")
    val inodeSaturation = booleanPreferencesKey("inode_saturation")
    val inodeCount = intPreferencesKey("inode_count")

    val metadataOutput = stringPreferencesKey("metadata_output")
    val stripExif = booleanPreferencesKey("strip_exif")
    val stripIcc = booleanPreferencesKey("strip_icc")
    val shredOriginal = booleanPreferencesKey("shred_original")

    val showHidden = booleanPreferencesKey("show_hidden")
    val sortBy = stringPreferencesKey("sort_by")
    val sortDesc = booleanPreferencesKey("sort_desc")
}

private inline fun <reified E : Enum<E>> Preferences.enum(key: Preferences.Key<String>, fallback: E): E {
    val raw = this[key] ?: return fallback
    return runCatching { enumValueOf<E>(raw) }.getOrDefault(fallback)
}

class SettingsRepository(private val context: Context) {

    val flow: Flow<AppSettings> = context.settingsStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            themeFamily = p.enum(K.themeFamily, d.themeFamily),
            themeMode = p.enum(K.themeMode, d.themeMode),
            amoledBlack = p[K.amoled] ?: d.amoledBlack,
            compactList = p[K.compactList] ?: d.compactList,
            showThumbnails = p[K.showThumbnails] ?: d.showThumbnails,
            edgeSwipeBack = p[K.edgeSwipe] ?: d.edgeSwipeBack,
            haptics = p[K.haptics] ?: d.haptics,
            keepScreenOn = p[K.keepScreenOn] ?: d.keepScreenOn,
            lockOnLaunch = p[K.lockOnLaunch] ?: d.lockOnLaunch,
            lockBeforeDestruction = p[K.lockBeforeDestruction] ?: d.lockBeforeDestruction,
            allowDeviceCredential = p[K.allowCredential] ?: d.allowDeviceCredential,
            autoLockSeconds = p[K.autoLockSeconds] ?: d.autoLockSeconds,
            blockScreenshots = p[K.blockScreenshots] ?: d.blockScreenshots,
            method = p.enum(K.method, d.method),
            randomSource = p.enum(K.randomSource, d.randomSource),
            bufferKib = p[K.bufferKib] ?: d.bufferKib,
            verifyAfterWrite = p[K.verify] ?: d.verifyAfterWrite,
            syncEachPass = p[K.syncEachPass] ?: d.syncEachPass,
            renameRounds = p[K.renameRounds] ?: d.renameRounds,
            truncateBeforeDelete = p[K.truncate] ?: d.truncateBeforeDelete,
            resetTimestamps = p[K.resetTimestamps] ?: d.resetTimestamps,
            removeEmptyDirs = p[K.removeEmptyDirs] ?: d.removeEmptyDirs,
            followSymlinks = p[K.followSymlinks] ?: d.followSymlinks,
            requireTypedConfirmation = p[K.typedConfirm] ?: d.requireTypedConfirmation,
            dryRun = p[K.dryRun] ?: d.dryRun,
            freeSpaceReserveMb = p[K.freeReserveMb] ?: d.freeSpaceReserveMb,
            freeSpaceChunkMb = p[K.freeChunkMb] ?: d.freeSpaceChunkMb,
            wipeDirectoryEntries = p[K.wipeDirEntries] ?: d.wipeDirectoryEntries,
            inodeSaturation = p[K.inodeSaturation] ?: d.inodeSaturation,
            inodeTargetCount = p[K.inodeCount] ?: d.inodeTargetCount,
            metadataOutput = p.enum(K.metadataOutput, d.metadataOutput),
            stripExif = p[K.stripExif] ?: d.stripExif,
            stripColourProfiles = p[K.stripIcc] ?: d.stripColourProfiles,
            shredOriginalAfterClean = p[K.shredOriginal] ?: d.shredOriginalAfterClean,
            showHidden = p[K.showHidden] ?: d.showHidden,
            sortBy = p.enum(K.sortBy, d.sortBy),
            sortDescending = p[K.sortDesc] ?: d.sortDescending,
        )
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.settingsStore.edit(block)
    }

    suspend fun setThemeFamily(v: ThemeFamily) = edit { it[K.themeFamily] = v.name }
    suspend fun setThemeMode(v: ThemeMode) = edit { it[K.themeMode] = v.name }
    suspend fun setAmoled(v: Boolean) = edit { it[K.amoled] = v }
    suspend fun setCompactList(v: Boolean) = edit { it[K.compactList] = v }
    suspend fun setShowThumbnails(v: Boolean) = edit { it[K.showThumbnails] = v }
    suspend fun setEdgeSwipe(v: Boolean) = edit { it[K.edgeSwipe] = v }
    suspend fun setHaptics(v: Boolean) = edit { it[K.haptics] = v }
    suspend fun setKeepScreenOn(v: Boolean) = edit { it[K.keepScreenOn] = v }

    suspend fun setLockOnLaunch(v: Boolean) = edit { it[K.lockOnLaunch] = v }
    suspend fun setLockBeforeDestruction(v: Boolean) = edit { it[K.lockBeforeDestruction] = v }
    suspend fun setAllowDeviceCredential(v: Boolean) = edit { it[K.allowCredential] = v }
    suspend fun setAutoLockSeconds(v: Int) = edit { it[K.autoLockSeconds] = v }
    suspend fun setBlockScreenshots(v: Boolean) = edit { it[K.blockScreenshots] = v }

    suspend fun setMethod(v: ShredMethod) = edit { it[K.method] = v.name }
    suspend fun setRandomSource(v: RandomSourceKind) = edit { it[K.randomSource] = v.name }
    suspend fun setBufferKib(v: Int) = edit { it[K.bufferKib] = v }
    suspend fun setVerify(v: Boolean) = edit { it[K.verify] = v }
    suspend fun setSyncEachPass(v: Boolean) = edit { it[K.syncEachPass] = v }
    suspend fun setRenameRounds(v: Int) = edit { it[K.renameRounds] = v }
    suspend fun setTruncate(v: Boolean) = edit { it[K.truncate] = v }
    suspend fun setResetTimestamps(v: Boolean) = edit { it[K.resetTimestamps] = v }
    suspend fun setRemoveEmptyDirs(v: Boolean) = edit { it[K.removeEmptyDirs] = v }
    suspend fun setFollowSymlinks(v: Boolean) = edit { it[K.followSymlinks] = v }
    suspend fun setTypedConfirm(v: Boolean) = edit { it[K.typedConfirm] = v }
    suspend fun setDryRun(v: Boolean) = edit { it[K.dryRun] = v }

    suspend fun setFreeReserveMb(v: Int) = edit { it[K.freeReserveMb] = v }
    suspend fun setFreeChunkMb(v: Int) = edit { it[K.freeChunkMb] = v }
    suspend fun setWipeDirEntries(v: Boolean) = edit { it[K.wipeDirEntries] = v }
    suspend fun setInodeSaturation(v: Boolean) = edit { it[K.inodeSaturation] = v }
    suspend fun setInodeCount(v: Int) = edit { it[K.inodeCount] = v }

    suspend fun setMetadataOutput(v: MetadataOutput) = edit { it[K.metadataOutput] = v.name }
    suspend fun setStripExif(v: Boolean) = edit { it[K.stripExif] = v }
    suspend fun setStripIcc(v: Boolean) = edit { it[K.stripIcc] = v }
    suspend fun setShredOriginal(v: Boolean) = edit { it[K.shredOriginal] = v }

    suspend fun setShowHidden(v: Boolean) = edit { it[K.showHidden] = v }
    suspend fun setSortBy(v: SortBy) = edit { it[K.sortBy] = v.name }
    suspend fun setSortDescending(v: Boolean) = edit { it[K.sortDesc] = v }

    suspend fun resetAll() = edit { it.clear() }
}
