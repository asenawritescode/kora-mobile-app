package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AttentionRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private lateinit var db: KoraDatabase
    private var answer: () -> Any = { error("unset") }
    private val asked = mutableListOf<Pair<String, Map<String, String>>>()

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

    @After fun close() = db.close()

    private fun load() =
        runBlocking {
            val reader =
                EngineReader { _, path, query ->
                    asked += path to query
                    answer()
                }
            AttentionRepository(db.localDao, plain, reader).load(scope)
        }

    private fun row(n: Int) = """{"id":"r$n","title":"Task $n","message":"\n First $n\nsecond","kind":"task"}"""

    private fun page(
        rows: Int,
        next: String? = null,
    ): JSONObject {
        val items = (1..rows).joinToString(",") { row(it) }
        val cursor = next?.let { "\"$it\"" } ?: "null"
        return JSONObject("""{"items":[$items],"next_cursor":$cursor}""")
    }

    @Test fun asksForFiveTasksNeedingAction() {
        answer = { page(2) }
        load()
        assertEquals("/api/v2/requests", asked.single().first)
        assertEquals("needs_action", asked.single().second["view"])
        assertEquals("task", asked.single().second["kind"])
        assertEquals("5", asked.single().second["limit"])
    }

    @Test fun decodesItemsAndTheFirstLineOfTheMessage() {
        answer = { page(2) }
        val loaded = load() as AttentionLoad.Loaded
        assertEquals(AttentionItem("r1", "Task 1", "First 1", "task"), loaded.items.first())
        assertEquals(false, loaded.more)
    }

    @Test fun nextCursorMeansMore() {
        answer = { page(5, next = "abc") }
        val loaded = load() as AttentionLoad.Loaded
        assertEquals(5, loaded.items.size)
        assertTrue(loaded.more)
    }

    @Test fun anEmptyInboxIsLoadedWithNoItems() {
        answer = { page(0) }
        assertEquals(AttentionLoad.Loaded(emptyList(), more = false, fromCache = false), load())
    }

    @Test fun offlineUsesTheLastGoodPage() {
        answer = { page(3) }
        load()
        answer = { throw KoraError("network_error", "offline", retryable = true) }
        val loaded = load() as AttentionLoad.Loaded
        assertTrue(loaded.fromCache)
        assertEquals(3, loaded.items.size)
    }

    @Test fun offlineWithNothingSavedFails() {
        answer = { throw KoraError("network_error", "offline", retryable = true) }
        assertTrue(load() is AttentionLoad.Failed)
    }
}
