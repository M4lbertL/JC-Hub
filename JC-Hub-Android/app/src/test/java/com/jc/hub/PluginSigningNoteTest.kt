package com.jc.hub

import android.content.Context
import com.jc.hub.data.HubStore
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PluginSigningNoteTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    @Before fun reset() {
        context.deleteDatabase("jc-hub.db")
        context.getSharedPreferences("reference-notes", 0).edit().clear().commit()
    }
    @Test fun addsReferenceWithoutChangingExistingNotesAndKeepsEdits() {
        HubStore(context).use { store ->
            store.save("notes", "Personal", "Keep this", id = "personal")
            PluginSigningNote.ensure(context, store)
            assertEquals(2, store.list("notes").size)
            val reference = store.list("notes").first { it.id == PluginSigningNote.ID }
            assertTrue(reference.body.contains("com.jc.tools.budget"))
            assertTrue(reference.body.contains("androiddebugkey"))
            store.save("notes", "My reference", "User edit", id = reference.id)
            PluginSigningNote.ensure(context, store)
            assertEquals("User edit", store.list("notes").first { it.id == reference.id }.body)
            assertEquals("Keep this", store.list("notes").first { it.id == "personal" }.body)
        }
    }
    @Test fun deletedReferenceStaysDeleted() {
        HubStore(context).use { store ->
            PluginSigningNote.ensure(context, store)
            store.delete(PluginSigningNote.ID)
            PluginSigningNote.ensure(context, store)
            assertTrue(store.list("notes").isEmpty())
        }
    }
}
