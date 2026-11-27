package io.github.hexrelic.scorch.core

enum class JobKind(val label: String) {
    SHRED("Shredding"),
    FREE_SPACE("Wiping free space"),
    METADATA("Cleaning metadata"),
}

sealed interface JobState {
    data object Idle : JobState

    data class Running(
        val kind: JobKind,
        val currentItem: String,
        val itemIndex: Int,
        val itemCount: Int,
        val passIndex: Int,
        val passCount: Int,
        val passLabel: String,
        val verifying: Boolean,
        val bytesDone: Long,
        val bytesTotal: Long,
        val bytesPerSecond: Double,
        val etaSeconds: Double,
        val startedAt: Long,
        val indeterminate: Boolean = false,
    ) : JobState

    data class Finished(
        val kind: JobKind,
        val itemsProcessed: Int,
        val itemsFailed: Int,
        val bytesWritten: Long,
        val elapsedMillis: Long,
        val cancelled: Boolean,
        val errors: List<String>,
        /** Per-item step trace, so a surprising outcome can be diagnosed on the device. */
        val notes: List<String> = emptyList(),
        /** Files the job created, for MediaStore refresh and for telling the user where they are. */
        val producedPaths: List<String> = emptyList(),
    ) : JobState
}

class JobCancelledException : Exception("Job cancelled by user")

/**
 * Sink the engine writes progress into. Implementations are expected to throttle, the engine
 * calls [addBytes] once per block.
 */
interface ProgressSink {
    fun checkCancelled()
    fun addBytes(count: Long)
    fun setItem(name: String, index: Int, count: Int)
    fun setPass(index: Int, count: Int, label: String, verifying: Boolean)
    fun setTotalBytes(total: Long)
    fun setIndeterminate(indeterminate: Boolean)
}
