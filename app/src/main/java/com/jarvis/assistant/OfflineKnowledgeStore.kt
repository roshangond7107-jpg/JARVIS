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
        val normalizedQuery = query.trim().lowercase(java.util.Locale.ROOT)
        val words = Regex("[\\p{L}\\p{N}]+").findAll(normalizedQuery).map { it.value }
            .filter { it.length > 2 || it == "ph" || it.any(Char::isDigit) }.distinct().toList()
        if (words.isEmpty()) return emptyList()
        // Terms are JSON string arrays; quoted matching avoids false hits such as "atom" in "anatomy".
        val where = words.joinToString(" OR ") { "LOWER(terms) LIKE ?" }
        val args = words.map { "%\\\"$it\\\"%" }.toTypedArray()
        val found = mutableListOf<Pair<StoredChunk, Int>>()
        readableDatabase.query(
            "chunks", arrayOf("source_id", "subject", "class_level", "chapter", "content", "terms"),
            where, args, null, null, null, (limit * 12).coerceAtMost(240).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val encodedTerms = JSONArray(cursor.getString(5))
                val terms = (0 until encodedTerms.length()).map { encodedTerms.getString(it) }.toSet()
                val overlap = words.count { it in terms }
                val content = cursor.getString(4)
                val chapter = cursor.getString(3)
                val subject = cursor.getString(1)
                val phraseBonus = if (normalizedQuery.length >= 4 && content.lowercase(java.util.Locale.ROOT).contains(normalizedQuery)) 4 else 0
                val metadataBonus = if (chapter.lowercase(java.util.Locale.ROOT).contains(normalizedQuery) ||
                    subject.lowercase(java.util.Locale.ROOT).contains(normalizedQuery)) 2 else 0
                val score = overlap * 3 + phraseBonus + metadataBonus
                found += StoredChunk(cursor.getString(0), subject, cursor.getInt(2),
                    chapter, content, terms) to score
            }
        }
        return found.sortedWith(compareByDescending<Pair<StoredChunk, Int>> { it.second }
            .thenBy { it.first.chapter }.thenBy { it.first.text.length })
            .take(limit).map { it.first }
    }

    data class StoredCard(
        val prompt: String,
        val answer: String,
        val subject: String,
        val chapter: String
    )

    fun randomCard(subjectQuery: String? = null): StoredCard? {
        val normalized = subjectQuery?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotBlank() }
        val selection = if (normalized == null) null else "LOWER(s.subject) LIKE ?"
        val args = if (normalized == null) null else arrayOf("%$normalized%")
        return readableDatabase.rawQuery(
            "SELECT c.prompt, c.answer, s.subject, s.chapter " +
                "FROM cards c INNER JOIN sources s ON s.source_id = c.source_id " +
                (if (selection == null) "" else "WHERE $selection ") +
                "ORDER BY RANDOM() LIMIT 1",
            args
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else StoredCard(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3))
        }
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
