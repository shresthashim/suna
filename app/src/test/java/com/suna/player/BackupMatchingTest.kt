package com.suna.player

import com.suna.player.data.BackupPath
import com.suna.player.data.Media
import com.suna.player.data.matchBackupFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMatchingTest {
    private val file = Media("content://primary/52", "lab", "One.flac", "Songs", false, size = 550)
    private val path = BackupPath(file.folder, file.file, file.size)
    private val card = file.copy(uri = "content://card/85")

    @Test fun twoBackupRowsCannotBothClaimOneRecording() {
        val old = mapOf("old-a" to path, "old-b" to path)
        assertTrue(matchBackupFiles(old, listOf(file)).isEmpty())
        assertTrue(matchBackupFiles(old, listOf(file, card)).isEmpty())
    }

    @Test fun exactReferencesWinRegardlessOfArchiveAndDeviceOrdering() {
        val old = mapOf("old" to path, file.uri to path)
        for (order in listOf(old, old.toList().reversed().toMap())) {
            assertEquals(mapOf(file.uri to file), matchBackupFiles(order, listOf(file)))
            assertEquals(mapOf(file.uri to file), matchBackupFiles(order, listOf(card, file)))
        }
        val both = mapOf(file.uri to path, card.uri to path)
        assertEquals(mapOf(file.uri to file, card.uri to card), matchBackupFiles(both, listOf(card, file)))
    }

    @Test fun aReusedUriRequiresTheSameFolderNameAndSize() {
        val old = mapOf(file.uri to path)
        for (different in listOf(file.copy(folder = "Other"), file.copy(file = "Other.flac"), file.copy(size = 620))) {
            assertTrue(matchBackupFiles(old, listOf(different)).isEmpty())
            assertEquals(mapOf(file.uri to card), matchBackupFiles(old, listOf(different, card)))
        }
    }

    @Test fun everyMatchedDestinationIsUniqueInALargeLibrary() {
        val local = List(5_000) { file.copy(uri = "content://new/$it", folder = "Disc ${it / 2}") }
        val incoming = local.mapIndexed { i, row ->
            val uri = if (i % 2 == 0) row.uri else "content://old/$i"
            uri to BackupPath(row.folder, row.file, row.size)
        }.toMap()
        val resolved = matchBackupFiles(incoming, local.reversed())
        assertEquals(2_500, resolved.size)
        assertEquals(resolved.size, resolved.values.map(Media::uri).toSet().size)
    }
}
