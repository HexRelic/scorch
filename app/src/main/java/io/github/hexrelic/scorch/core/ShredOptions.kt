package io.github.hexrelic.scorch.core

/**
 * Where a metadata-stripped image is written.
 *
 * COPY_ALONGSIDE is the default because it cannot lose data: the original file is never opened
 * for writing. IN_PLACE is the mode that preserves the file's identity, and therefore its
 * MediaStore row, but it does write to the original.
 */
enum class MetadataOutput(val label: String, val summary: String) {
    COPY_ALONGSIDE(
        "Write a cleaned copy alongside",
        "Creates name_clean.ext next to the original and never touches the original. The " +
            "original keeps its metadata, so delete it yourself once you have checked the copy.",
    ),
    IN_PLACE(
        "Rewrite the original in place",
        "Same path, same inode, same gallery entry. Overwrites the original's bytes, so a " +
            "failure mid-write leaves a staging copy to recover from rather than a clean file.",
    ),
}

/** Everything the destruction engine needs, snapshotted from settings when a job starts. */
data class ShredOptions(
    val method: ShredMethod = ShredMethod.RANDOM2_ZERO,
    val randomSource: RandomSourceKind = RandomSourceKind.AES_CTR,
    val bufferBytes: Int = 1 shl 20,
    val verifyAfterWrite: Boolean = true,
    val syncEachPass: Boolean = true,
    val renameRounds: Int = 3,
    val truncateBeforeDelete: Boolean = true,
    val resetTimestamps: Boolean = true,
    val removeEmptyDirs: Boolean = true,
    val followSymlinks: Boolean = false,
    val dryRun: Boolean = false,
    // Free space wiping
    val freeSpaceReserveMb: Int = 64,
    val freeSpaceChunkMb: Int = 256,
    val wipeDirectoryEntries: Boolean = true,
    val inodeSaturation: Boolean = false,
    val inodeTargetCount: Int = 20_000,
    // Metadata cleaning
    val metadataOutput: MetadataOutput = MetadataOutput.COPY_ALONGSIDE,
    val stripExif: Boolean = true,
    val stripColourProfiles: Boolean = false,
    val shredOriginalAfterClean: Boolean = true,
) {
    /** Work units per byte of payload: one per write pass, plus one per verification read. */
    val workFactorPerByte: Int
        get() = method.passCount * (if (verifyAfterWrite) 2 else 1)
}
