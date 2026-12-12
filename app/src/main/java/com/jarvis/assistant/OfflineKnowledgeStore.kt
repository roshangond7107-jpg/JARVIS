package com.jarvis.assistant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

/**
 * Persistent on-device knowledge store. No network access or external service is used.
 * Re-learning the same source replaces its previous index instead of duplicating it.
 */
class OfflineKnowledgeStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "jarvis_neet_knowledge.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE sources (
                source_id TEXT PRIMARY KEY,
                subject TEXT NOT NULL,
                class_level INTEGER NOT NULL,
                chapter TEXT NOT NULL,
                learned_at INTEGER NOT NULL,
                pass_count INTEGER NOT NULL,
                chunk_count INTEGER NOT NULL
            )
        """.trimIndent())
        db.execSQL("""
            CREATE TABLE chunks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source_id TEXT NOT NULL,
                subject TEXT NOT NULL,
                class_level INTEGER NOT NULL,
                chapter TEXT NOT NULL,
                content TEXT NOT NULL,
                terms TEXT NOT NULL,
                FOREIGN KEY(source_id) REFERENCES sources(source_id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX chunks_source_idx ON chunks(source_id)")
        db.execSQL("CREATE INDEX chunks_subject_class_idx ON chunks(subject, class_level, chapter)")
        db.execSQL("""
            CREATE TABLE cards (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source_id TEXT NOT NULL,
                prompt TEXT NOT NULL,
                answer TEXT NOT NULL,
                FOREIGN KEY(source_id) REFERENCES sources(source_id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX cards_source_idx ON cards(source_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema changes must be additive and explicitly versioned in future releases.
    }

    fun save(result: OfflineLearningEngine.LearningResult) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("chunks", "source_id = ?", arrayOf(result.sourceId))
            db.delete("cards", "source_id = ?", arrayOf(result.sourceId))
            db.delete("sources", "source_id = ?", arrayOf(result.sourceId))

            val source = ContentValues().apply {
                put("source_id", result.sourceId)
                put("subject", result.chunks.firstOrNull()?.subject.orEmpty())
                put("class_level", result.chunks.firstOrNull()?.classLevel ?: 11)
                put("chapter", result.chunks.firstOrNull()?.chapter.orEmpty())
                put("learned_at", System.currentTimeMillis())
                put("pass_count", result.passes.size)
                put("chunk_count", result.chunks.size)
            }
            db.insertOrThrow("sources", null, source)

            result.chunks.forEach { chunk ->
                val values = ContentValues().apply {
                    put("source_id", chunk.sourceId)
                    put("subject", chunk.subject)
                    put("class_level", chunk.classLevel)
                    put("chapter", chunk.chapter)
                    put("content", chunk.text)
                    put("terms", JSONArray(chunk.terms.toList()).toString())
                }
                db.insertOrThrow("chunks", null, values)
            }
            (result.definitions + result.reviewQuestions).distinctBy { it.prompt + it.answer }.forEach { card ->
                val values = ContentValues().apply {
                    put("source_id", card.sourceId)
                    put("prompt", card.prompt)
                    put("answer", card.answer)
                }
                db.insertOrThrow("cards", null, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    data class StoredChunk(
        val sourceId: String, val subject: String, val classLevel: Int,
        val chapter: String, val text: String, val terms: Set<String>
    )

    fun search(query: String, limit: Int = 8): List<StoredChunk> {
        if (query.isBlank() || limit <= 0) return emptyList()
        val words = Regex("[\\p{L}\\p{N}]+").findAll(query.lowercase()).map { it.value }
            .filter { it.length > 2 }.distinct().toList()
        if (words.isEmpty()) return emptyList()
        val where = words.joinToString(" OR ") { "LOWER(terms) LIKE ?" }
        val args = words.map { "%\\"$it\\"%" }.toTypedArray()
        val found = mutableListOf<Pair<StoredChunk, Int>>()
        readableDatabase.query(
            "chunks", arrayOf("source_id", "subject", "class_level", "chapter", "content", "terms"),
            where, args, null, null, null, (limit * 4).coerceAtMost(100).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val encodedTerms = JSONArray(cursor.getString(5))
                val terms = (0 until encodedTerms.length()).map { encodedTerms.getString(it) }.toSet()
                val score = words.count { it in terms }
                found += StoredChunk(cursor.getString(0), cursor.getString(1), cursor.getInt(2),
                    cursor.getString(3), cursor.getString(4), terms) to score
            }
        }
        return found.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    fun sourceCount(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM sources", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    fun chunkCount(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM chunks", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }

    fun learnedSources(): List<String> {
        val ids = mutableListOf<String>()
        readableDatabase.query("sources", arrayOf("source_id"), null, null, null, null, "subject, class_level, chapter")
            .use { cursor -> while (cursor.moveToNext()) ids += cursor.getString(0) }
        return ids
    }

    fun deleteSource(sourceId: String) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("chunks", "source_id = ?", arrayOf(sourceId))
            writableDatabase.delete("cards", "source_id = ?", arrayOf(sourceId))
            writableDatabase.delete("sources", "source_id = ?", arrayOf(sourceId))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }
}
