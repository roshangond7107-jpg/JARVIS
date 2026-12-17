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
    SQLiteOpenHelper(context.applicationContext, "jarvis_neet_knowledge.db", null, 2) {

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
                review_count INTEGER NOT NULL DEFAULT 0,
                correct_count INTEGER NOT NULL DEFAULT 0,
                last_reviewed INTEGER NOT NULL DEFAULT 0,
                due_at INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(source_id) REFERENCES sources(source_id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX cards_source_idx ON cards(source_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE cards ADD COLUMN review_count INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE cards ADD COLUMN correct_count INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE cards ADD COLUMN last_reviewed INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE cards ADD COLUMN due_at INTEGER NOT NULL DEFAULT 0")
        }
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
        val coreTerms = OfflineQueryIntelligence.terms(normalizedQuery)
        val expandedTerms = OfflineQueryIntelligence.expand(coreTerms)
        val coreTermSet = coreTerms.toSet()
        val aliasTerms = expandedTerms.filterNot { it in coreTermSet }
        if (expandedTerms.isEmpty()) return emptyList()
        // Exact JSON-term matching avoids partial-word noise. Core words score most;
        // aliases improve recall for Hinglish/Hindi and common NCERT vocabulary.
        val where = expandedTerms.joinToString(" OR ") { "LOWER(terms) LIKE ?" }
        val args = expandedTerms.map { "%\\\"$it\\\"%" }.toTypedArray()
        val found = mutableListOf<Pair<StoredChunk, Int>>()
        readableDatabase.query(
            "chunks", arrayOf("source_id", "subject", "class_level", "chapter", "content", "terms"),
            where, args, null, null, null, (limit * 20).coerceAtMost(400).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val encodedTerms = JSONArray(cursor.getString(5))
                val terms = (0 until encodedTerms.length()).map { encodedTerms.getString(it) }.toSet()
                val coreHits = coreTerms.count { it in terms }
                val aliasHits = aliasTerms.count { it in terms }
                val content = cursor.getString(4)
                val lowerContent = content.lowercase(java.util.Locale.ROOT)
                val chapter = cursor.getString(3)
                val subject = cursor.getString(1)
                val phraseBonus = if (normalizedQuery.length >= 4 && lowerContent.contains(normalizedQuery)) 12 else 0
                val coverageBonus = if (coreTerms.isNotEmpty()) coreHits * 8 / coreTerms.size else 0
                val metadataBonus = if (chapter.lowercase(java.util.Locale.ROOT).contains(normalizedQuery) ||
                    subject.lowercase(java.util.Locale.ROOT).contains(normalizedQuery)) 6 else 0
                val score = coreHits * 10 + aliasHits * 2 + coverageBonus + phraseBonus + metadataBonus
                found += StoredChunk(cursor.getString(0), subject, cursor.getInt(2),
                    chapter, content, terms) to score
            }
        }
        return found.sortedWith(compareByDescending<Pair<StoredChunk, Int>> { it.second }
            .thenBy { it.first.chapter }.thenBy { it.first.text.length })
            .take(limit).map { it.first }
    }

    data class StoredCard(
        val sourceId: String,
        val prompt: String,
        val answer: String,
        val subject: String,
        val chapter: String,
        val reviewCount: Int = 0
    )

    fun randomCard(subjectQuery: String? = null): StoredCard? {
        val normalized = subjectQuery?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf { it.isNotBlank() }
        val selection = if (normalized == null) "" else "WHERE LOWER(s.subject) LIKE ? "
        val args = if (normalized == null) arrayOf(System.currentTimeMillis().toString())
            else arrayOf("%$normalized%", System.currentTimeMillis().toString())
        return readableDatabase.rawQuery(
            "SELECT c.source_id, c.prompt, c.answer, s.subject, s.chapter, c.review_count " +
                "FROM cards c INNER JOIN sources s ON s.source_id = c.source_id " +
                selection +
                "ORDER BY CASE WHEN c.due_at <= ? THEN 0 ELSE 1 END, c.due_at ASC, " +
                "c.review_count ASC, RANDOM() LIMIT 1",
            args
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else StoredCard(cursor.getString(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getInt(5))
        }
    }

    fun recordCardReview(card: StoredCard, recalled: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        val dueAt = StudyReviewPolicy.nextDueAt(nowMillis, card.reviewCount, recalled)
        val values = ContentValues().apply {
            put("review_count", card.reviewCount + 1)
            put("last_reviewed", nowMillis)
            put("due_at", dueAt)
        }
        val db = writableDatabase
        db.update("cards", values, "source_id = ? AND prompt = ? AND answer = ?",
            arrayOf(card.sourceId, card.prompt, card.answer))
        if (recalled) {
            db.execSQL("UPDATE cards SET correct_count = correct_count + 1 WHERE source_id = ? AND prompt = ? AND answer = ?",
                arrayOf(card.sourceId, card.prompt, card.answer))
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
