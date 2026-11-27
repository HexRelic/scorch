package io.github.hexrelic.scorch.core

/**
 * Wear level of the phone's internal flash, where the phone lets an app see it.
 *
 * eMMC and UFS chips keep two standard health values: "life time estimation" in 10% steps
 * (separately for the SLC cache, type A, and the main area, type B) and "pre end of life",
 * how much of the spare block pool is used up. Linux exports them in sysfs. There is no public
 * Android API for them: Android 15 added one, but only for system apps. Most phones' SELinux
 * policy also keeps ordinary apps out of these sysfs files, so on many phones the answer is
 * simply [Health.Unavailable]. Scorch never uses root to get around that.
 *
 * Why a shredder cares: a worn chip has retired more blocks, and retired blocks keep whatever
 * they held last, out of reach of any app. On a worn chip overwriting is less dependable, and
 * the chip itself is closer to failing.
 */
object StorageHealth {

    enum class Chip(val label: String) { EMMC("eMMC"), UFS("UFS") }

    enum class Spare(val label: String) {
        NORMAL("normal"), WARNING("80% of spare blocks used"), URGENT("90% of spare blocks used")
    }

    enum class Verdict { HEALTHY, WORN, CRITICAL }

    sealed interface Health {
        data class Known(
            val chip: Chip,
            /** Rated life used, as a 10% band: 10, 20 means "between 10% and 20%". Null if unreported. */
            val usedFrom: Int?,
            val usedTo: Int?,
            val spare: Spare?,
            val source: String,
        ) : Health {
            val verdict: Verdict
                get() = when {
                    spare == Spare.URGENT || (usedFrom ?: 0) >= 90 -> Verdict.CRITICAL
                    spare == Spare.WARNING || (usedFrom ?: 0) >= 70 -> Verdict.WORN
                    else -> Verdict.HEALTHY
                }

            val usedLabel: String?
                get() = when {
                    usedFrom == null -> null
                    usedFrom >= 100 -> "more than 100%"
                    else -> "$usedFrom to $usedTo%"
                }
        }

        data class Unavailable(val reason: String) : Health
    }

    /** "0x02", "02", "2" and the like; null for anything else. */
    fun parseByte(raw: String?): Int? {
        val text = raw?.trim()?.lowercase() ?: return null
        if (text.isEmpty()) return null
        val value = if (text.startsWith("0x")) text.drop(2).toIntOrNull(16) else text.toIntOrNull(16)
        return value?.takeIf { it in 0..0xFF }
    }

    /**
     * Life time estimation register: 0x01 = 0-10% used ... 0x0A = 90-100%, 0x0B = past its
     * rated life. 0x00 means the chip doesn't say. Returns the band, or null.
     */
    fun lifeBand(value: Int?): IntRange? = when (value) {
        null, 0 -> null
        in 1..10 -> ((value - 1) * 10)..(value * 10)
        11 -> 100..100
        else -> null
    }

    fun spare(value: Int?): Spare? = when (value) {
        1 -> Spare.NORMAL
        2 -> Spare.WARNING
        3 -> Spare.URGENT
        else -> null
    }

    /** Combines the two estimations (the worse one counts) and the spare block state. */
    fun combine(chip: Chip, lifeA: Int?, lifeB: Int?, preEol: Int?, source: String): Health {
        val bands = listOfNotNull(lifeBand(lifeA), lifeBand(lifeB))
        val spare = spare(preEol)
        if (bands.isEmpty() && spare == null) {
            return Health.Unavailable("The ${chip.label} chip reports no wear values.")
        }
        val worst = bands.maxByOrNull { it.first }
        return Health.Known(chip, usedFrom = worst?.first, usedTo = worst?.last, spare = spare, source = source)
    }

    /** The eMMC "life_time" file holds both estimations: "0x01 0x02" (type A, type B). */
    fun parseEmmcLifeTime(raw: String?): Pair<Int?, Int?> {
        val parts = raw?.trim()?.split(Regex("\\s+")).orEmpty()
        return parseByte(parts.getOrNull(0)) to parseByte(parts.getOrNull(1))
    }

    /**
     * Looks through sysfs with [read] (file contents, or null if missing or denied) and [list]
     * (directory entries, or null). Both are parameters so tests can pass a fake tree.
     */
    class Reader(
        private val read: (String) -> String?,
        private val list: (String) -> List<String>?,
    ) {
        fun read(): Health {
            emmc()?.let { return it }
            ufs()?.let { return it }
            return Health.Unavailable(
                "This phone doesn't let apps read its storage chip's wear level, or doesn't report " +
                    "it. Most phones block it for apps without root, and Scorch doesn't use root.",
            )
        }

        private fun emmc(): Health? {
            val devices = buildList {
                list(MMC_HOSTS)?.filter { it.startsWith("mmc") }?.forEach { host ->
                    list("$MMC_HOSTS/$host")?.filter { it.startsWith("$host:") }?.forEach { add("$MMC_HOSTS/$host/$it") }
                }
                add("/sys/block/mmcblk0/device")
            }.distinct()
            for (dir in devices) {
                // SD cards sit on the same bus but are type "SD" and have no such registers.
                val type = read("$dir/type")?.trim()
                if (type != null && type != "MMC") continue
                val (a, b) = parseEmmcLifeTime(read("$dir/life_time"))
                val eol = parseByte(read("$dir/pre_eol_info"))
                if (a == null && b == null && eol == null) continue
                return combine(Chip.EMMC, a, b, eol, dir)
            }
            return null
        }

        private fun ufs(): Health? {
            val dirs = buildList {
                for (parent in UFS_PARENTS) {
                    list(parent)?.forEach { child ->
                        if (list("$parent/$child/health_descriptor") != null || read("$parent/$child/health_descriptor/eol_info") != null) {
                            add("$parent/$child/health_descriptor")
                        }
                    }
                }
                addAll(UFS_FIXED)
            }.distinct()
            for (dir in dirs) {
                val a = parseByte(read("$dir/life_time_estimation_a"))
                val b = parseByte(read("$dir/life_time_estimation_b"))
                val eol = parseByte(read("$dir/eol_info"))
                if (a == null && b == null && eol == null) continue
                return combine(Chip.UFS, a, b, eol, dir)
            }
            return null
        }

        private companion object {
            const val MMC_HOSTS = "/sys/class/mmc_host"
            val UFS_PARENTS = listOf(
                "/sys/bus/platform/drivers/ufshcd",
                "/sys/devices/platform/soc",
                "/sys/devices/platform",
            )
            val UFS_FIXED = listOf(
                "/sys/devices/platform/ufshc/health_descriptor",
                "/sys/class/ufs/ufshcd0/device/health_descriptor",
            )
        }
    }
}
