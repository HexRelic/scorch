package io.github.hexrelic.scorch.core

/** One overwrite pass. FIXED carries the literal byte value written across the whole file. */
sealed class Pass(val label: String) {
    data object Random : Pass("random")
    data class Fixed(val byte: Byte) : Pass(
        when (byte) {
            0x00.toByte() -> "zero"
            0xFF.toByte() -> "ones"
            else -> "0x%02X".format(byte)
        },
    )

    companion object {
        val ZERO = Fixed(0x00)
        val ONES = Fixed(0xFF.toByte())
    }
}

/**
 * Overwrite schedules.
 *
 * Note on nomenclature: DOD_5220_22M_E is the historical three pass sequence from the US
 * NISPOM operating manual (fixed byte, its complement, then pseudorandom with verification).
 * RANDOM2_ZERO is the "two random plus a zero fill" variant that several consumer wipers
 * label "DoD 3-pass"; it is not the NISPOM sequence. Both are offered so the label matches
 * whatever the operator expects. On any modern flash device neither is meaningfully stronger
 * than a single random pass; see README, "What overwriting can and cannot do".
 */
enum class ShredMethod(
    val label: String,
    val summary: String,
    val passes: List<Pass>,
) {
    ZERO_1(
        label = "Single pass, zero fill",
        summary = "One pass of 0x00. Fastest. Leaves an obviously wiped, all zero extent.",
        passes = listOf(Pass.ZERO),
    ),
    RANDOM_1(
        label = "Single pass, cryptographic random",
        summary = "One pass of CSPRNG output. Recommended for flash storage.",
        passes = listOf(Pass.Random),
    ),
    RANDOM2_ZERO(
        label = "3 pass: random, random, zero",
        summary = "Two random passes followed by a zero fill. Commonly labelled \"DoD 3-pass\".",
        passes = listOf(Pass.Random, Pass.Random, Pass.ZERO),
    ),
    DOD_5220_22M_E(
        label = "3 pass: DoD 5220.22-M (E)",
        summary = "0x00, then 0xFF, then random. The actual NISPOM three pass sequence.",
        passes = listOf(Pass.ZERO, Pass.ONES, Pass.Random),
    ),
    SCHNEIER_7(
        label = "7 pass: Schneier",
        summary = "0xFF, 0x00, then five random passes. Slow; included for completeness.",
        passes = listOf(Pass.ONES, Pass.ZERO, Pass.Random, Pass.Random, Pass.Random, Pass.Random, Pass.Random),
    ),
    ;

    val passCount: Int get() = passes.size

    companion object {
        /** The three the UI surfaces first. The rest live behind "advanced methods". */
        val primary = listOf(ZERO_1, RANDOM_1, RANDOM2_ZERO)
        val advanced = listOf(DOD_5220_22M_E, SCHNEIER_7)
    }
}

enum class RandomSourceKind(val label: String, val summary: String) {
    AES_CTR(
        "AES-256-CTR keystream",
        "SecureRandom seeds a key and nonce once, then AES in counter mode produces the " +
            "stream. Uses the ARMv8 crypto extensions, so it saturates the flash controller.",
    ),
    SECURE_RANDOM(
        "SecureRandom directly",
        "Every block comes straight from the platform CSPRNG. Slower, no practical gain " +
            "in unpredictability.",
    ),
}

enum class SortBy(val label: String) { NAME("Name"), SIZE("Size"), MODIFIED("Modified"), TYPE("Type") }
