package com.jc.hub.data
import android.content.Context
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class HubStoreTest {
    private lateinit var context: Context
    private lateinit var store: HubStore
    @Before fun setup() {
        context=RuntimeEnvironment.getApplication()
        context.deleteDatabase("jc-hub.db")
        store=HubStore(context)
    }
    @After fun cleanup() { store.close();context.deleteDatabase("jc-hub.db") }
    @Test fun notesSurviveCloseAndUpdate() {
        store.save("notes","First","Body",id="note-1")
        store.close();store=HubStore(context)
        assertEquals("Body",store.list("notes").single().body)
        store.save("notes","Revised","Second body",id="note-1")
        assertEquals("Revised",store.list("notes").single().title)
        assertEquals("Second body",store.list("notes").single().body)
    }
    @Test fun taskCompletionAndDeletionPersist() {
        store.save("tasks","Task","Details",id="task-1")
        store.save("tasks","Task edited","Details",done=true,id="task-1")
        store.close();store=HubStore(context)
        assertTrue(store.list("tasks").single().done)
        store.delete("task-1");assertTrue(store.list("tasks").isEmpty())
    }
    @Test fun budgetUsesSignedMinorUnitsAndSeparateKinds() {
        store.save("budget","Income","",10001,id="income")
        store.save("budget","Food","",-1234,id="expense")
        store.save("notes","Note","",id="note")
        assertEquals(8767L,store.list("budget").sumOf {it.amount})
        assertEquals(1,store.list("notes").size)
        assertTrue(store.list("notes' OR 1=1 --").isEmpty())
    }
    @Test fun secretsAndEmptyTitlesAreRejected() {
        for(kind in listOf("passwords","authenticator","unknown")) {
            try {store.save(kind,"Title","");fail()} catch(expected: IllegalArgumentException) {}
        }
        try {store.save("notes"," ","");fail()} catch(expected: IllegalArgumentException) {}
    }
}
