package io.github.hexrelic.scorch.core

import io.github.hexrelic.scorch.core.StorageHealth.Health
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageHealthTest {

    @Test
    fun registerValuesParse() {
        assertEquals(2, StorageHealth.parseByte("0x02\n"))
        assertEquals(11, StorageHealth.parseByte("0B"))
        assertNull(StorageHealth.parseByte("n/a"))
        assertEquals(10..20, StorageHealth.lifeBand(2))
        assertEquals(100..100, StorageHealth.lifeBand(11))
        assertNull(StorageHealth.lifeBand(0))
        assertEquals(1 to 3, StorageHealth.parseEmmcLifeTime("0x01 0x03\n"))
    }

    @Test
    fun theWorseValueDecides() {
        val worn = StorageHealth.combine(StorageHealth.Chip.UFS, 1, 8, 1, "x") as Health.Known
        assertEquals(70, worn.usedFrom)
        assertEquals(StorageHealth.Verdict.WORN, worn.verdict)

        val spareLow = StorageHealth.combine(StorageHealth.Chip.EMMC, 1, 1, 3, "x") as Health.Known
        assertEquals(StorageHealth.Verdict.CRITICAL, spareLow.verdict)

        val fine = StorageHealth.combine(StorageHealth.Chip.EMMC, 2, 1, 1, "x") as Health.Known
        assertEquals(StorageHealth.Verdict.HEALTHY, fine.verdict)
        assertEquals("10 to 20%", fine.usedLabel)
    }

    @Test
    fun readerFindsEmmcAndSkipsSdCards() {
        val files = mapOf(
            "/sys/class/mmc_host/mmc1/mmc1:aaaa/type" to "SD",
            "/sys/class/mmc_host/mmc1/mmc1:aaaa/life_time" to "0x0A 0x0A",
            "/sys/class/mmc_host/mmc0/mmc0:0001/type" to "MMC",
            "/sys/class/mmc_host/mmc0/mmc0:0001/life_time" to "0x02 0x03",
            "/sys/class/mmc_host/mmc0/mmc0:0001/pre_eol_info" to "0x01",
        )
        val dirs = mapOf(
            "/sys/class/mmc_host" to listOf("mmc1", "mmc0"),
            "/sys/class/mmc_host/mmc0" to listOf("mmc0:0001", "power"),
            "/sys/class/mmc_host/mmc1" to listOf("mmc1:aaaa"),
        )
        val health = StorageHealth.Reader(files::get, dirs::get).read() as Health.Known
        assertEquals(StorageHealth.Chip.EMMC, health.chip)
        assertEquals(20, health.usedFrom)
    }

    @Test
    fun readerFindsUfs() {
        val base = "/sys/bus/platform/drivers/ufshcd/1d84000.ufshc/health_descriptor"
        val files = mapOf("$base/life_time_estimation_a" to "0x01", "$base/life_time_estimation_b" to "0x09", "$base/eol_info" to "0x02")
        val dirs = mapOf("/sys/bus/platform/drivers/ufshcd" to listOf("1d84000.ufshc"), base to listOf("eol_info"))
        val health = StorageHealth.Reader(files::get, dirs::get).read() as Health.Known
        assertEquals(StorageHealth.Chip.UFS, health.chip)
        assertEquals(StorageHealth.Verdict.WORN, health.verdict)
    }

    @Test
    fun deniedEverywhereIsUnavailable() {
        assertTrue(StorageHealth.Reader({ null }, { null }).read() is Health.Unavailable)
    }
}
