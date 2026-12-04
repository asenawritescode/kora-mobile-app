package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.NotificationKind
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class NotificationsRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val now = Instant.parse("2026-12-04T12:00:00Z").toEpochMilli()
    private lateinit var db: KoraDatabase
    private val seenAfter = mutableListOf<String?>()
    private val pauses = mutableListOf<Long>()
    private var attempts = ArrayDeque<() -> Flow<RealtimeFrame>>()

    private val plain =
        object : PayloadCipher {
            override fun encrypt(value: String) = value

            override fun decrypt(encoded: String) = encoded
        }

    @Before fun open() {
        db =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), KoraDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After fun close() {
        db.close()
    }

    private class ScriptOver : RuntimeException()

    private val repo by lazy {
        NotificationsRepository(
            db.localDao,
            plain,
            { _, after ->
                seenAfter += after
                attempts.removeFirstOrNull()?.invoke() ?: flow { throw ScriptOver() }
            },
            { now },
            { pauses += it },
        )
    }

    private fun event(
        id: String,
        type: String = "change",
        at: String = "2026-12-04T11:00:00Z",
        extra: String = "",
    ): RealtimeFrame {
        val head = """{"id":"$id","type":"$type","doctype":"Sale","doc_name":"S-1","occurred_at":"$at""""
        return RealtimeFrame.Data("$head$extra}")
    }

    private fun run(vararg script: () -> Flow<RealtimeFrame>) {
        attempts = ArrayDeque(script.toList())
        try {
            runBlocking { repo.follow(scope) }
        } catch (_: ScriptOver) {
            // The script ran out: the fake source ends the follower.
        }
    }

    private fun items() = runBlocking { repo.observe(scope).first() }

    private fun frames(vararg frames: RealtimeFrame): () -> Flow<RealtimeFrame> =
        {
            flow {
                frames.forEach { emit(it) }
            }
        }

    @Test fun `a change event becomes an unread entry and counts`() {
        run(frames(RealtimeFrame.Open, event("e1"), event("e2", at = "2026-12-04T11:30:00Z")))
        assertEquals(listOf("e2", "e1"), items().map { it.id })
        assertEquals(2, runBlocking { repo.unreadCount(scope).first() })
        assertEquals("Sale", items().first().doctype)
    }

    @Test fun `kinds follow the event type and heartbeats and request inbox events are not entries`() {
        run(
            frames(
                RealtimeFrame.Data("""{"type":"heartbeat"}"""),
                event("e1", type = "notification", extra = ""","title":"Stock is low","message":"Check shelf""""),
                event("e2", extra = ""","operation":"notification","payload":{"request_id":"r1"}"""),
                event("e3", extra = ""","operation":"notification","payload":{"title":"Hi"}"""),
            ),
        )
        val byId = items().associateBy { it.id }
        assertEquals(setOf("e1", "e3"), byId.keys)
        assertEquals("Stock is low", byId.getValue("e1").title)
        assertEquals("Hi", byId.getValue("e3").title)
        assertEquals(NotificationKind.Other, byId.getValue("e1").kind)
    }

    @Test fun `mark read and mark all read lower the unread count`() {
        run(frames(event("e1"), event("e2"), event("e3")))
        runBlocking {
            repo.markRead(scope, "e1")
            assertEquals(2, repo.unreadCount(scope).first())
            repo.markAllRead(scope)
            assertEquals(0, repo.unreadCount(scope).first())
        }
        assertEquals(3, items().size)
    }

    @Test fun `entries older than 30 days are dropped and recent ones kept`() {
        run(frames(event("old", at = "2026-11-03T11:00:00Z"), event("edge", at = "2026-11-05T12:00:00Z"), event("new")))
        assertEquals(listOf("new", "edge"), items().map { it.id })
        run(frames(event("another")))
        assertEquals(listOf("another", "new", "edge"), items().map { it.id })
    }

    @Test fun `a trim on start removes entries that have aged out`() {
        run(frames(event("a", at = "2026-11-05T12:00:00Z")))
        val later = now + 2 * 24 * 3_600_000L
        val aged = NotificationsRepository(db.localDao, plain, { _, _ -> flow { throw ScriptOver() } }, { later }, { })
        try {
            runBlocking { aged.follow(scope) }
        } catch (_: ScriptOver) {
        }
        assertTrue(runBlocking { db.localDao.entries(scope.key, "notification") }.isEmpty())
    }

    @Test fun `a dropped connection reconnects after the last event and does not store repeats`() {
        run(
            {
                flow {
                    emit(RealtimeFrame.Open)
                    emit(event("e1"))
                    throw IOException("reset")
                }
            },
            { flow { throw KoraError("network_error", "down", retryable = true) } },
            frames(RealtimeFrame.Open, event("e1"), event("e2", at = "2026-12-04T11:30:00Z")),
        )
        assertEquals(listOf(null, "e1", "e1", "e2"), seenAfter.take(4))
        assertEquals(listOf(2_000L, 4_000L, 2_000L), pauses.take(3))
        assertEquals(listOf("e2", "e1"), items().map { it.id })
    }

    @Test fun `a replay boundary becomes the cursor and the wait grows to a cap`() {
        run(
            frames(RealtimeFrame.Data("""{"type":"replay_complete","cursor":"c9"}""")),
            *Array(7) { { flow<RealtimeFrame> { throw IOException("down") } } },
        )
        assertEquals("c9", seenAfter[1])
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L, 60_000L, 60_000L), pauses.take(8))
    }

    @Test fun `authorization ended and a 401 stop following`() {
        run(frames(RealtimeFrame.Open, RealtimeFrame.Data("""{"type":"authorization_ended"}""")))
        assertEquals(RealtimeState.Unauthorized, repo.connection.value)
        assertEquals(1, seenAfter.size)
        seenAfter.clear()
        run({ flow { throw KoraError("http_401", "no", 401) } })
        assertEquals(1, seenAfter.size)
        assertTrue(pauses.isEmpty())
    }

    @Test fun `another person's feed is separate`() {
        run(frames(event("e1")))
        val other = Scope("instance", "https://example.test", "shop", "bob")
        assertTrue(runBlocking { repo.observe(other).first() }.isEmpty())
    }
}
