package com.jc.hub.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

data class Entry(val id: String, val kind: String, val title: String, val body: String,
    val amount: Long, val done: Boolean, val updated: Long)

/** App-private SQLite, only for notes/tasks/manual budget. Never store vault/TOTP secrets here. */
class HubStore(context: Context) : SQLiteOpenHelper(context, "jc-hub.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries(id TEXT PRIMARY KEY, kind TEXT NOT NULL,
            title TEXT NOT NULL, body TEXT NOT NULL, amount INTEGER NOT NULL,
            done INTEGER NOT NULL, updated INTEGER NOT NULL)""")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("A deliberate migration is required")
    }
    fun list(kind: String): List<Entry> = readableDatabase.query(
        "entries", null, "kind=?", arrayOf(kind), null, null, "updated DESC"
    ).use { c ->
        buildList {
            while(c.moveToNext()) add(Entry(
                c.getString(0),c.getString(1),c.getString(2),c.getString(3),
                c.getLong(4),c.getInt(5)!=0,c.getLong(6)))
        }
    }
    fun save(kind: String, title: String, body: String, amount: Long = 0, done: Boolean = false,
        id: String = UUID.randomUUID().toString()) {
        require(kind in setOf("notes","tasks","budget"))
        require(title.isNotBlank() && title.length<=120 && body.length<=20000)
        writableDatabase.insertWithOnConflict("entries", null, ContentValues().apply {
            put("id",id);put("kind",kind);put("title",title.trim());put("body",body)
            put("amount",amount);put("done",if(done)1 else 0);put("updated",System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it!=-1L) }
    }
    fun importEntries(entries:List<Entry>) {
        val db=writableDatabase;db.beginTransaction()
        try {
            entries.forEach { e->
                require(e.kind in setOf("notes","tasks","budget")&&e.title.isNotBlank()&&e.title.length<=120&&e.body.length<=20000)
                db.insertWithOnConflict("entries",null,ContentValues().apply{put("id",e.id);put("kind",e.kind);put("title",e.title);put("body",e.body);put("amount",e.amount);put("done",if(e.done)1 else 0);put("updated",e.updated)},SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {db.endTransaction()}
    }
    fun delete(id: String) { writableDatabase.delete("entries","id=?",arrayOf(id)) }
}
