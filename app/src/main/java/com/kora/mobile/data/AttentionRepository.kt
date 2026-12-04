package com.kora.mobile.data

import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** A task waiting for the person: [kind] is the Engine's request kind, [detail] the first line of its message. */
data class AttentionItem(
    val id: String,
    val title: String,
    val detail: String,
    val kind: String,
)

/** What "Needs your attention" gets: up to [AttentionRepository.PAGE_SIZE] tasks, or why there are none. */
sealed interface AttentionLoad {
    /** [more] is true when the Engine has another page. [fromCache] is true when the saved copy answered. */
    data class Loaded(
        val items: List<AttentionItem>,
        val more: Boolean,
        val fromCache: Boolean,
    ) : AttentionLoad

    /** The Engine could not be reached, or refused, and nothing is saved. */
    data class Failed(
        val error: KoraError?,
    ) : AttentionLoad
}

/** The tasks the person has to act on, from `/api/v2/requests?view=needs_action&kind=task`. */
class AttentionRepository(
    private val dao: LocalDao,
    private val vault: PayloadCipher,
    private val reader: EngineReader,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    constructor(http: KoraHttpClient, db: KoraDatabase, vault: PayloadCipher) :
        this(db.localDao, vault, { scope, path, query -> http.get(scope, path, query) })

    /** Network first; on any failure the last good page; [AttentionLoad.Failed] when there is neither. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun load(scope: Scope): AttentionLoad =
        try {
            val page = reader.get(scope, PATH, QUERY) as? JSONObject ?: throw KoraError("bad_response", "not an object")
            dao.putEntry(LocalEntry(scope.key, KEY, vault.encrypt(page.toString()), clock(), CATEGORY))
            decode(page, fromCache = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            savedCopy(scope) ?: AttentionLoad.Failed(error as? KoraError)
        }

    private suspend fun savedCopy(scope: Scope): AttentionLoad? {
        val saved = dao.getEntry(scope.key, KEY)?.let { vault.decrypt(it.encryptedPayload) } ?: return null
        val page = runCatching { JSONTokener(saved).nextValue() }.getOrNull() as? JSONObject ?: return null
        return decode(page, fromCache = true)
    }

    private fun decode(
        page: JSONObject,
        fromCache: Boolean,
    ): AttentionLoad.Loaded {
        val rows = page.optJSONArray("items").objects()
        val items = rows.take(PAGE_SIZE).mapNotNull(::item)
        val next = !page.isNull("next_cursor") && page.optString("next_cursor").isNotEmpty()
        return AttentionLoad.Loaded(items, more = next || rows.size > PAGE_SIZE, fromCache = fromCache)
    }

    private fun item(json: JSONObject): AttentionItem? {
        val id = json.optString("id")
        if (id.isEmpty()) return null
        val detail =
            json
                .optString("message")
                .lineSequence()
                .map(String::trim)
                .firstOrNull(String::isNotEmpty)
                .orEmpty()
        return AttentionItem(id, json.optString("title").ifBlank { detail }, detail, json.optString("kind"))
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    companion object {
        /** Studio's home shows five tasks. */
        const val PAGE_SIZE = 5
        private const val PATH = "/api/v2/requests"
        private const val KEY = "today:attention"
        private const val CATEGORY = "requests"
        private val QUERY =
            mapOf(
                "view" to "needs_action",
                "kind" to "task",
                "limit" to PAGE_SIZE.toString(),
                "overdue_only" to "false",
            )
    }
}
