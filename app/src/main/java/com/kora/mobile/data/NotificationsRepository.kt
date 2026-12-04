package com.kora.mobile.data

import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One thing the stream reports: it is open, or here is one event's JSON. */
sealed interface RealtimeFrame {
    data object Open : RealtimeFrame

    data class Data(
        val json: String,
    ) : RealtimeFrame
}

/** Where the live stream stands. [Unauthorized] means sign in again; the repository stops asking until then. */
enum class RealtimeState { Idle, Connecting, Connected, Reconnecting, Unauthorized }

/** The Engine's event stream. The flow ends or throws when the connection drops; [after] resumes from an event id. */
fun interface RealtimeSource {
    fun stream(
        scope: Scope,
        after: String?,
    ): Flow<RealtimeFrame>
}

/**
 * The notification feed. Studio has no server list, so this is the same: it follows the Engine's event stream, keeps
 * what arrives for 30 days in the encrypted local store, and counts what is unread. The stream is followed only while
 * the caller runs [follow] (the app in the foreground); nothing polls.
 */
class NotificationsRepository(
    private val dao: LocalDao,
    private val vault: PayloadCipher,
    private val source: RealtimeSource,
    private val clock: () -> Long = System::currentTimeMillis,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    private val state = MutableStateFlow(RealtimeState.Idle)

    /** The state of the live stream, for a "reconnecting" hint. */
    val connection: StateFlow<RealtimeState> = state.asStateFlow()

    /** Newest first; entries older than 30 days are not shown even before they are removed. */
    fun observe(scope: Scope): Flow<List<NotificationItem>> =
        dao.observeEntries(scope.key, CATEGORY).map { entries ->
            val cutoff = clock() - KEEP_MS
            entries
                .mapNotNull { vault.decrypt(it.encryptedPayload)?.let(NotificationItem::fromJson) }
                .filter { it.occurredAt >= cutoff }
                .sortedWith(compareByDescending<NotificationItem> { it.occurredAt }.thenBy { it.id })
        }

    fun unreadCount(scope: Scope): Flow<Int> = observe(scope).map { items -> items.count { !it.read } }

    suspend fun markRead(
        scope: Scope,
        id: String,
    ) {
        val entry = dao.getEntry(scope.key, entryKey(id)) ?: return
        val item = vault.decrypt(entry.encryptedPayload)?.let(NotificationItem::fromJson) ?: return
        if (!item.read) save(scope, item.copy(read = true))
    }

    suspend fun markAllRead(scope: Scope) {
        dao.entries(scope.key, CATEGORY).forEach { entry ->
            val item = vault.decrypt(entry.encryptedPayload)?.let(NotificationItem::fromJson)
            if (item != null && !item.read) save(scope, item.copy(read = true))
        }
    }

    /** Forgets the feed of [scope] (sign-out). */
    suspend fun clear(scope: Scope) {
        dao.deleteEntries(scope.key, CATEGORY)
        dao.deleteEntries(scope.key, CURSOR_CATEGORY)
    }

    /**
     * Follows the stream and stores what arrives, reconnecting after a drop (2 s, doubling up to 60 s, reset once a
     * connection opens) and resuming after the last event seen. Runs until cancelled, or returns when the Engine says
     * the session is over. Call it while the app is in the foreground.
     */
    suspend fun follow(scope: Scope) {
        trim(scope)
        var cursor = dao.getEntry(scope.key, CURSOR_KEY)?.let { vault.decrypt(it.encryptedPayload) }
        var wait = FIRST_WAIT_MS
        state.value = RealtimeState.Connecting
        while (true) {
            try {
                source.stream(scope, cursor).collect { frame ->
                    when (frame) {
                        RealtimeFrame.Open -> {
                            state.value = RealtimeState.Connected
                            wait = FIRST_WAIT_MS
                        }
                        is RealtimeFrame.Data -> {
                            cursor = take(scope, frame.json) ?: cursor
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                state.value = RealtimeState.Idle
                throw cancelled
            } catch (_: SessionEnded) {
                state.value = RealtimeState.Unauthorized
                return
            } catch (denied: KoraError) {
                if (denied.status in DENIED) {
                    state.value = RealtimeState.Unauthorized
                    return
                }
            } catch (_: java.io.IOException) {
                // A dropped connection: wait and reconnect below.
            }
            state.value = RealtimeState.Reconnecting
            pause(wait)
            wait = (wait * BACKOFF).coerceAtMost(MAX_WAIT_MS)
        }
    }

    private class SessionEnded : RuntimeException()

    /** Stores one event; returns the cursor to resume from (the event id, or the replay boundary), if it moved. */
    private suspend fun take(
        scope: Scope,
        json: String,
    ): String? {
        val parsed = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val type = parsed.optString("type")
        if (type == "authorization_ended") throw SessionEnded()
        val next = parsed.optString(if (type == "replay_complete") "cursor" else "id").ifEmpty { null }
        val item = NotificationItem.fromEvent(json, clock())
        if (item != null && dao.getEntry(scope.key, entryKey(item.id)) == null) {
            save(scope, item)
            trim(scope)
        }
        next?.let {
            dao.putEntry(LocalEntry(scope.key, CURSOR_KEY, vault.encrypt(it), clock(), CURSOR_CATEGORY))
        }
        return next
    }

    private suspend fun save(
        scope: Scope,
        item: NotificationItem,
    ) = dao.putEntry(LocalEntry(scope.key, entryKey(item.id), vault.encrypt(item.toJson()), item.occurredAt, CATEGORY))

    /** Removes entries older than 30 days and, past [MAX_KEPT], the oldest ones. */
    private suspend fun trim(scope: Scope) {
        val cutoff = clock() - KEEP_MS
        val entries = dao.entries(scope.key, CATEGORY).sortedByDescending { it.fetchedAt }
        entries
            .filterIndexed { index, entry -> entry.fetchedAt < cutoff || index >= MAX_KEPT }
            .forEach { dao.deleteEntry(scope.key, it.entryKey) }
    }

    private companion object {
        fun entryKey(id: String) = "n:$id"

        const val CATEGORY = "notification"
        const val CURSOR_CATEGORY = "notification_cursor"
        const val CURSOR_KEY = "cursor"
        val KEEP_MS = TimeUnit.DAYS.toMillis(30)
        const val MAX_KEPT = 200
        const val FIRST_WAIT_MS = 2_000L
        const val MAX_WAIT_MS = 60_000L
        const val BACKOFF = 2
        val DENIED = 401..403
    }
}
