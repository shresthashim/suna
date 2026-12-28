package com.suna.player

import androidx.lifecycle.SavedStateHandle
import com.suna.player.data.Mix
import com.suna.player.ui.*
import org.junit.Assert.*
import org.junit.Test

class DocumentPickerTest {
    @Test fun resultKeepsOriginalTrackWithoutRequestingAnotherPicker() {
        val handle = SavedStateHandle()
        val picker = DocumentPicker(handle)
        picker.request(FileAction.Lyrics, "content://music/first", null)
        picker.started(checkNotNull(picker.pending))
        assertNull(picker.pending)

        val restored = DocumentPicker(SavedStateHandle(mapOf("picker" to handle.get<Array<String>>("picker"))))
        assertNull(restored.pending)
        assertEquals(FileRequest(FileAction.Lyrics, "content://music/first"), restored.finish())
        assertNull(restored.finish())
    }

    @Test fun canceledExportAndNewCoverKeepSeparateDestinations() {
        val picker = DocumentPicker(SavedStateHandle())
        picker.request(FileAction.Export, null, Mix("a", "Evening"))
        picker.started(checkNotNull(picker.pending))
        assertEquals(FileRequest(FileAction.Export, "a", "Evening"), picker.finish())
        picker.request(FileAction.Cover, null, Mix("b", "Dawn"))
        picker.started(checkNotNull(picker.pending))
        assertEquals("b", picker.finish()?.id)
        picker.request(FileAction.Subtitle, null, null)
        assertNull(picker.pending)
    }
}
