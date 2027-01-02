package com.suna.player

import com.suna.player.design.CoverDisk
import com.suna.player.design.coverLifetime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoverDiskTest {
    @get:Rule val directory = TemporaryFolder()
    private val key = "youtube:onlineSong1"
    private val image = byteArrayOf(0, 3, 6, 9)

    @Test fun honorsExplicitFreshnessAndConservativeLimits() {
        assertEquals(12_000L, coverLifetime("public, Max-Age=17", "5"))
        assertEquals(604_800_000L, coverLifetime("max-age=730000", null))
        assertEquals(0L, coverLifetime("max-age=1", "2"))
        assertEquals(0L, coverLifetime("max-age=20", "invalid"))
        for (control in listOf(null, "public", "max-age=12, private", "no-cache, max-age=12",
            "Max-Age=15, no-store", "max-age=7, max-age=5", "max-age=-1", "max-age=oops")) {
            assertEquals(0L, coverLifetime(control, null))
        }
    }

    @Test fun readsOnlyEligibleFreshBytesAndClearsAfterOptOut() {
        val root = directory.newFolder()
        var now = System.currentTimeMillis()
        val disk = CoverDisk(root, { now })
        for (invalid in listOf("audius:sample", "content://local", "youtube:../../file", "https://example.org"))
            disk.write(invalid, image, 5000)
        disk.write(key, image, 0)
        disk.write(key, image, 5000) { false }
        assertTrue(root.listFiles()!!.isEmpty())
        disk.write(key, image, 5000)
        assertFalse(root.listFiles()!!.single().name.contains("onlineSong1"))
        assertArrayEquals(image, CoverDisk(root, { now }).read(key))
        now += 5000
        assertNull(disk.read(key))
        disk.write(key, image, 5000)
        now--
        assertNull(disk.read(key))
        disk.write(key, image, 5000)
        disk.clear()
        assertNull(disk.read(key))
    }

    @Test fun capsFileCountAndBytesAndIgnoresTruncatedFiles() {
        val root = directory.newFolder()
        val disk = CoverDisk(root, limit = 39, capacity = 2)
        repeat(5) { disk.write("youtube:onlineSong$it", image, 2000) }
        assertEquals(1, root.listFiles()!!.size)
        val more = CoverDisk(root, capacity = 2)
        repeat(5) { more.write("youtube:onlineSong$it", image, 2000) }
        assertEquals(2, root.listFiles()!!.size)
        more.clear()
        more.write(key, image, 2000)
        root.listFiles()!!.single().writeBytes(byteArrayOf(1))
        assertNull(more.read(key))
        more.write(key, ByteArray(650001), 2000)
        assertTrue(root.listFiles()!!.isEmpty())
    }
}
