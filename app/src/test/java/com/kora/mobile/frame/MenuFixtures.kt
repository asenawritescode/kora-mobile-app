package com.kora.mobile.frame

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NavigationRepository
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener

/** Builds the [FrameModel] of a navigation fixture case (`navigation/<case>/`) through the real repository. */
internal object MenuFixtures {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")

    private val plain =
        object : PayloadCipher {
            override fun encrypt(value: String) = value

            override fun decrypt(encoded: String) = encoded
        }

    fun frame(case: String): FrameModel {
        val db =
            Room
                .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), KoraDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        try {
            val repository = NavigationRepository(db.localDao, plain, { _, path, _ -> read(case, path) })
            return (runBlocking { repository.load(scope) } as NavigationLoad.Loaded).frame
        } finally {
            db.close()
        }
    }

    /** Serves the case file for a path, unwrapped the way the HTTP client unwraps `data`. */
    private fun read(
        case: String,
        path: String,
    ): Any {
        val file =
            when (path) {
                "/api/v1/system/navigation" -> "navigation"
                "/api/v1/system/page-manifests" -> "page-manifests"
                else -> "requests"
            }
        val raw =
            checkNotNull(javaClass.getResource("/navigation/$case/$file.json")) { "missing $case/$file" }.readText()
        return (JSONTokener(raw).nextValue() as JSONObject).get("data")
    }
}
