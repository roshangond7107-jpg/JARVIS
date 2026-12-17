package com.jarvis.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts conversation history, Quick Notes, and the backend token with an AES-256 key held by Android Keystore.
 * The key is non-exportable and never stored in app preferences or source control.
 */
object LocalConversationStore {
    private const val PREFS = "jarvis_local"
    private const val LEGACY_KEY = "conversation_v1"
    private const val ENCRYPTED_KEY = "conversation_v2_encrypted"
    private const val KEY_ALIAS = "jarvis_conversation_aes_v1"
    private const val QUICK_NOTES_KEY = "quick_notes_v2_encrypted"
    private const val LEGACY_NOTES_KEY = "quick_notes_v1"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun load(context: Context): List<ChatMessage> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val encrypted = prefs.getString(ENCRYPTED_KEY, null)
        if (encrypted != null) return decode(decrypt(encrypted))

        // One-time migration: encrypt legacy plain JSON before deleting the old value.
        val legacy = prefs.getString(LEGACY_KEY, null) ?: return emptyList()
        val restored = parse(legacy)
        save(context, restored)
        check(prefs.edit().remove(LEGACY_KEY).commit()) {
            "Encrypted history was saved, but legacy cleanup did not complete."
        }
        return restored
    }

    fun save(context: Context, messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.takeLast(100).forEach { message ->
            array.put(JSONObject().apply {
                put("fromUser", message.fromUser)
                put("text", message.text.take(8_000))
                put("sources", JSONArray().apply {
                    message.sources.take(12).forEach { source ->
                        put(JSONObject().put("title", source.title.take(200)).put("url", source.url.take(2_000)))
                    }
                })
            })
        }
        val encrypted = encrypt(array.toString())
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ENCRYPTED_KEY, encrypted)
            .remove(LEGACY_KEY)
            .commit()) { "Could not save encrypted conversation history." }
    }


    data class SavedSession(val id: String, val title: String, val updatedAt: Long, val messages: List<ChatMessage>)
    data class SavedMemory(val id: String, val text: String, val createdAt: Long)

    fun loadSessions(context: Context): List<SavedSession> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val encoded = prefs.getString("conversation_sessions_v1_encrypted", null)
        if (encoded == null) {
            val legacy = load(context)
            if (legacy.isEmpty()) return emptyList()
            val migrated = SavedSession("default", legacy.firstOrNull { it.fromUser }?.text?.take(48) ?: "Chat",
                System.currentTimeMillis(), legacy)
            saveSessions(context, listOf(migrated))
            return listOf(migrated)
        }
        val root = JSONArray(decrypt(encoded))
        return (0 until root.length()).mapNotNull { index ->
            val item = root.optJSONObject(index) ?: return@mapNotNull null
            val messages = parse(item.optJSONArray("messages")?.toString() ?: "[]")
            val id = item.optString("id").take(80)
            if (id.isBlank()) null else SavedSession(id, item.optString("title").take(100).ifBlank { "Chat" },
                item.optLong("updatedAt"), messages)
        }.takeLast(30)
    }

    fun saveSessions(context: Context, sessions: List<SavedSession>) {
        val root = JSONArray()
        sessions.takeLast(30).forEach { session ->
            val messages = JSONArray()
            session.messages.takeLast(80).forEach { message ->
                messages.put(JSONObject().apply {
                    put("fromUser", message.fromUser)
                    put("text", message.text.take(4_000))
                    put("sources", JSONArray().apply {
                        message.sources.take(8).forEach { source ->
                            put(JSONObject().put("title", source.title.take(160)).put("url", source.url.take(1_500)))
                        }
                    })
                })
            }
            root.put(JSONObject().put("id", session.id.take(80)).put("title", session.title.take(100))
                .put("updatedAt", session.updatedAt).put("messages", messages))
        }
        val encrypted = encrypt(root.toString())
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("conversation_sessions_v1_encrypted", encrypted)
            .commit()) { "Could not save conversation archive securely." }
    }

    fun loadMemories(context: Context): List<SavedMemory> {
        val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("jarvis_memories_v1_encrypted", null) ?: return emptyList()
        val root = JSONArray(decrypt(encoded))
        return (0 until root.length()).mapNotNull { index ->
            val item = root.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val text = item.optString("text").trim().take(500)
            if (id.isBlank() || text.isBlank()) null else SavedMemory(id, text, item.optLong("createdAt"))
        }.take(100)
    }

    fun saveMemories(context: Context, memories: List<SavedMemory>) {
        val root = JSONArray()
        memories.take(100).forEach { memory ->
            root.put(JSONObject().put("id", memory.id.take(80)).put("text", memory.text.take(500))
                .put("createdAt", memory.createdAt))
        }
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("jarvis_memories_v1_encrypted", encrypt(root.toString()))
            .commit()) { "Could not save JARVIS memory securely." }
    }

    fun saveClientToken(context: Context, token: String) {
        val encrypted = encrypt(token)
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("client_token_v1_encrypted", encrypted)
            .commit()) { "Could not save the backend access token securely." }
    }

    fun loadClientToken(context: Context): String? {
        val encrypted = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("client_token_v1_encrypted", null) ?: return null
        return decrypt(encrypted)
    }

    fun clearClientToken(context: Context) {
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove("client_token_v1_encrypted")
            .commit()) { "Could not remove the saved backend access token." }
    }

    fun loadQuickNotes(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(QUICK_NOTES_KEY, null)?.let { encrypted ->
            val array = JSONArray(decrypt(encrypted))
            return (0 until array.length()).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotBlank() }?.take(500)
            }.take(50)
        }
        val legacy = prefs.getStringSet(LEGACY_NOTES_KEY, null)?.toList().orEmpty()
        if (legacy.isNotEmpty()) {
            saveQuickNotes(context, legacy)
            check(prefs.edit().remove(LEGACY_NOTES_KEY).commit()) {
                "Encrypted notes were saved, but legacy cleanup did not complete."
            }
        }
        return legacy.take(50).map { it.take(500) }
    }

    fun saveQuickNotes(context: Context, notes: List<String>) {
        val array = JSONArray()
        notes.take(50).forEach { note -> array.put(note.take(500)) }
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(QUICK_NOTES_KEY, encrypt(array.toString()))
            .remove(LEGACY_NOTES_KEY)
            .commit()) { "Could not save encrypted Quick Notes." }
    }

    fun clear(context: Context) {
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(ENCRYPTED_KEY)
            .remove(LEGACY_KEY)
            .commit()) { "Could not clear saved conversation history." }
    }

    private fun parse(json: String): List<ChatMessage> {
        val array = JSONArray(json)
        val start = (array.length() - 100).coerceAtLeast(0)
        return (start until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val text = item.optString("text").take(8_000)
            if (text.isBlank() || text == "JARVIS is thinking…") null
            else {
                val sourcesJson = item.optJSONArray("sources")
                val sources = buildList {
                    if (sourcesJson != null) {
                        for (sourceIndex in 0 until minOf(sourcesJson.length(), 12)) {
                            val source = sourcesJson.optJSONObject(sourceIndex) ?: continue
                            val title = source.optString("title").trim().take(200)
                            val url = source.optString("url").trim().take(2_000)
                            val parsed = runCatching { java.net.URI(url) }.getOrNull()
                            if (title.isNotBlank() && parsed?.scheme.equals("https", true) &&
                                !parsed?.host.isNullOrBlank() && parsed?.userInfo == null) {
                                add(ChatSource(title, parsed.toASCIIString()))
                            }
                        }
                    }
                }
                ChatMessage(item.optBoolean("fromUser"), text, sources)
            }
        }
    }

    private fun decode(plainText: String): List<ChatMessage> = parse(plainText)

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = cipher.iv + ciphertext
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > IV_BYTES) { "Encrypted conversation data is incomplete." }
        val iv = combined.copyOfRange(0, IV_BYTES)
        val ciphertext = combined.copyOfRange(IV_BYTES, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
