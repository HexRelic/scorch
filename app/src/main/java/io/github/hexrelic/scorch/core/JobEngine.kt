package io.github.hexrelic.scorch.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single global destruction worker. Only one job runs at a time by construction: the UI can
 * only reach it through [ShredService], and [busy] is checked before a job is accepted.
 *
 * Throughput is smoothed with an exponentially weighted moving average so the ETA does not
 * thrash when the flash controller stalls on a garbage collection cycle.
 */
object JobEngine {

    private val _state = MutableStateFlow<JobState>(JobState.Idle)
    val state: StateFlow<JobState> = _state.asStateFlow()

    private val cancelFlag = AtomicBoolean(false)
    private val running = AtomicBoolean(false)

    /** Handed to the service by the UI immediately before startForegroundService. */
    @Volatile
    var pending: JobRequest? = null

    val busy: Boolean get() = running.get()

    fun requestCancel() {
        cancelFlag.set(true)
    }

    fun acknowledge() {
        if (!running.get()) _state.value = JobState.Idle
    }

    fun run(request: JobRequest) {
        if (!running.compareAndSet(false, true)) return
        cancelFlag.set(false)
        val started = System.currentTimeMillis()
        val tracker = Tracker(kindOf(request), started)
        val errors = ArrayList<String>()
        val notes = ArrayList<String>()
        val produced = ArrayList<String>()
        var processed = 0
        var failed = 0
        if (request.options.dryRun) notes += "dry run: nothing was written, renamed or unlinked"
        try {
            when (request) {
                is JobRequest.Shred -> {
                    val shredder = Shredder(request.options, tracker)
                    val roots = request.paths.map(::File)
                    tracker.setIndeterminate(true)
                    val files = shredder.expand(roots)
                    tracker.setTotalBytes(shredder.estimateWorkBytes(files))
                    tracker.setIndeterminate(false)
                    files.forEachIndexed { index, file ->
                        tracker.checkCancelled()
                        tracker.setItem(file.name, index + 1, files.size)
                        try {
                            shredder.shred(file)
                            processed++
                        } catch (e: JobCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            failed++
                            errors += "${file.absolutePath}: ${e.message ?: e.javaClass.simpleName}"
                        }
                    }
                    shredder.removeEmptyDirectories(roots)
                }

                is JobRequest.FreeSpace -> {
                    val wiper = FreeSpaceWiper(request.options, tracker)
                    try {
                        val result = wiper.wipe(File(request.volumeRoot))
                        processed = result.filesCreated
                    } catch (e: JobCancelledException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        errors += "${request.volumeRoot}: ${e.message ?: e.javaClass.simpleName}"
                    }
                }

                is JobRequest.Metadata -> {
                    val shredder = Shredder(request.options, tracker)
                    val files = request.paths.map(::File).filter { it.isFile }
                    tracker.setTotalBytes(files.sumOf { it.length() }.coerceAtLeast(1L))
                    files.forEachIndexed { index, file ->
                        tracker.checkCancelled()
                        tracker.setItem(file.name, index + 1, files.size)
                        tracker.setPass(1, 1, "rewriting container", verifying = false)
                        try {
                            val report = MetadataCleaner.clean(file, request.options, shredder)
                            report.outputPath?.let(produced::add)
                            notes += report.steps.map { "${file.name}: $it" }
                            processed++
                        } catch (e: JobCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            failed++
                            errors += "${file.name}: ${e.message ?: e.javaClass.simpleName}"
                        }
                        tracker.addBytes(file.length().coerceAtLeast(1L))
                    }
                }
            }
            _state.value = JobState.Finished(
                kind = kindOf(request),
                itemsProcessed = processed,
                itemsFailed = failed,
                bytesWritten = tracker.bytesDone,
                elapsedMillis = System.currentTimeMillis() - started,
                cancelled = false,
                errors = errors,
                notes = notes,
                producedPaths = produced,
            )
        } catch (_: JobCancelledException) {
            _state.value = JobState.Finished(
                kind = kindOf(request),
                itemsProcessed = processed,
                itemsFailed = failed,
                bytesWritten = tracker.bytesDone,
                elapsedMillis = System.currentTimeMillis() - started,
                cancelled = true,
                errors = errors,
                notes = notes,
                producedPaths = produced,
            )
        } catch (e: Exception) {
            _state.value = JobState.Finished(
                kind = kindOf(request),
                itemsProcessed = processed,
                itemsFailed = failed + 1,
                bytesWritten = tracker.bytesDone,
                elapsedMillis = System.currentTimeMillis() - started,
                cancelled = false,
                errors = errors + (e.message ?: e.javaClass.simpleName),
                notes = notes,
                producedPaths = produced,
            )
        } finally {
            running.set(false)
            pending = null
        }
    }

    private fun kindOf(request: JobRequest): JobKind = when (request) {
        is JobRequest.Shred -> JobKind.SHRED
        is JobRequest.FreeSpace -> JobKind.FREE_SPACE
        is JobRequest.Metadata -> JobKind.METADATA
    }

    private class Tracker(val kind: JobKind, val startedAt: Long) : ProgressSink {
        var bytesDone = 0L
            private set
        private var bytesTotal = 0L
        private var item = ""
        private var itemIndex = 0
        private var itemCount = 0
        private var passIndex = 0
        private var passCount = 0
        private var passLabel = ""
        private var verifying = false
        private var indeterminate = false

        private var lastPublish = 0L
        private var lastSampleTime = startedAt
        private var lastSampleBytes = 0L
        private var rate = 0.0

        override fun checkCancelled() {
            if (JobEngine.cancelFlag.get()) throw JobCancelledException()
        }

        override fun addBytes(count: Long) {
            bytesDone += count
            publish(false)
        }

        override fun setItem(name: String, index: Int, count: Int) {
            item = name; itemIndex = index; itemCount = count; publish(true)
        }

        override fun setPass(index: Int, count: Int, label: String, verifying: Boolean) {
            passIndex = index; passCount = count; passLabel = label
            this.verifying = verifying
            publish(true)
        }

        override fun setTotalBytes(total: Long) {
            bytesTotal = total; publish(true)
        }

        override fun setIndeterminate(indeterminate: Boolean) {
            this.indeterminate = indeterminate; publish(true)
        }

        private fun publish(force: Boolean) {
            val now = System.currentTimeMillis()
            if (!force && now - lastPublish < JobEngine.PUBLISH_INTERVAL_MS) return
            lastPublish = now

            val dt = (now - lastSampleTime) / 1000.0
            if (dt >= 0.4) {
                val instant = (bytesDone - lastSampleBytes) / dt
                rate = if (rate <= 0.0) instant else
                    (JobEngine.EWMA_ALPHA * instant) + ((1 - JobEngine.EWMA_ALPHA) * rate)
                lastSampleTime = now
                lastSampleBytes = bytesDone
            }
            val remaining = (bytesTotal - bytesDone).coerceAtLeast(0L)
            val eta = if (rate > 1.0) remaining / rate else Double.NaN

            JobEngine._state.value = JobState.Running(
                kind = kind,
                currentItem = item,
                itemIndex = itemIndex,
                itemCount = itemCount,
                passIndex = passIndex,
                passCount = passCount,
                passLabel = passLabel,
                verifying = verifying,
                bytesDone = bytesDone,
                bytesTotal = bytesTotal,
                bytesPerSecond = rate,
                etaSeconds = eta,
                startedAt = startedAt,
                indeterminate = indeterminate,
            )
        }
    }

    private const val PUBLISH_INTERVAL_MS = 120L
    private const val EWMA_ALPHA = 0.25
}
