package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CurrencyRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private lateinit var db: KoraDatabase
    private var offline = false
    private var reply: Any = JSONObject()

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

    private fun repository() =
        CurrencyRepository(db.localDao, plain, { _, path, _ ->
            check(path == "/api/v1/system/settings") { "unexpected path $path" }
            if (offline) throw KoraError("network_error", "offline", retryable = true)
            reply
        })

    private fun settings(
        code: String?,
        precision: Int?,
    ) = JSONObject().apply {
        code?.let { put("currency", it) }
        precision?.let { put("currency_precision", it) }
    }

    private data class Case(
        val name: String,
        val reply: Any,
        val savedText: String?,
        val offline: Boolean,
        val expected: Currency?,
    )

    private fun saved(code: String) = settings(code, 2).toString()

    @Test
    fun currencyFollowsEngineThenSavedCopyThenUnknown() {
        val cases =
            listOf(
                Case("engine answers", settings("USD", 2), null, false, Currency("USD", 2)),
                Case("engine answers zero decimals", settings("JPY", 0), null, false, Currency("JPY", 0)),
                Case("engine names no currency", settings(null, 2), null, false, null),
                Case("engine names blank currency", settings("", 2), null, false, null),
                Case("engine names no precision", settings("KES", null), null, false, null),
                Case("engine answers a list", JSONArray(), null, false, null),
                Case("offline with saved copy", settings("USD", 2), saved("USD"), true, Currency("USD", 2)),
                Case("online beats saved copy", settings("EUR", 2), saved("USD"), false, Currency("EUR", 2)),
                Case("offline with saved list", settings("USD", 2), JSONArray().toString(), true, null),
                Case("offline with broken saved copy", settings("USD", 2), "{not json", true, null),
                Case("offline and nothing saved", settings("USD", 2), null, true, null),
            )
        for (case in cases) {
            db.clearAllTables()
            case.savedText?.let { text ->
                runBlocking { db.localDao.putEntry(LocalEntry(scope.key, KEY, plain.encrypt(text), 0L, CATEGORY)) }
            }
            offline = case.offline
            reply = case.reply
            assertEquals(case.name, case.expected, runBlocking { repository().currency(scope) })
        }
    }

    @Test
    fun answerOnlineIsKeptForTheNextOfflineRead() {
        reply = settings("GBP", 2)
        assertEquals(Currency("GBP", 2), runBlocking { repository().currency(scope) })
        offline = true
        assertEquals(Currency("GBP", 2), runBlocking { repository().currency(scope) })
    }

    private companion object {
        const val KEY = "frame:site-settings"
        const val CATEGORY = "workspace"
    }
}
