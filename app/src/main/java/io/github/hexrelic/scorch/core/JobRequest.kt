package io.github.hexrelic.scorch.core

sealed interface JobRequest {
    val options: ShredOptions

    data class Shred(val paths: List<String>, override val options: ShredOptions) : JobRequest
    data class FreeSpace(val volumeRoot: String, override val options: ShredOptions) : JobRequest
    data class Metadata(val paths: List<String>, override val options: ShredOptions) : JobRequest
}
