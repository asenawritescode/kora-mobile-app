package com.kora.mobile.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.ApprovalCount
import com.kora.mobile.domain.GroupKind
import com.kora.mobile.domain.NavTab
import com.kora.mobile.domain.TabKind
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NavigationRepositoryTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private lateinit var db: KoraDatabase
    private var offline = false
    private var manifestStatus: Int? = null
    private var navigationStatus: Int? = null

    private val plain =
        object : PayloadCipher {
            override fun encrypt(value: String) = value

            override fun decrypt(encoded: String) = encoded
        }

    @Before fun open() {
        db =
            Room
                .inMemoryDatabaseBuilder(
                    ApplicationProvider.getApplicationContext<Context>(),
                    KoraDatabase::class.java,
                ).allowMainThreadQueries()
                .build()
    }

    @After fun close() {
        db.close()
    }

    /** Serves `navigation/<case>/<file>.json`, unwrapped the way the HTTP client unwraps `data`. */
    private fun repository(case: String) =
        NavigationRepository(db.localDao, plain, { _, path, _ ->
            if (offline) throw KoraError("network_error", "offline", retryable = true)
            navigationStatus?.let { if (path == "/api/v1/system/navigation") throw KoraError("http_$it", "no", it) }
            val file =
                when (path) {
                    "/api/v1/system/navigation" -> "navigation"
                    "/api/v1/system/page-manifests" ->
                        "page-manifests".also {
                            manifestStatus?.let { s ->
                                throw KoraError("http_$s", "no", s)
                            }
                        }
                    else -> "requests"
                }
            val raw =
                javaClass.getResource("/navigation/$case/$file.json")?.readText()
                    ?: throw KoraError("http_404", "none", 404)
            (JSONTokener(raw).nextValue() as JSONObject).get("data")
        })

    private fun load(case: String) = runBlocking { repository(case).load(scope) } as NavigationLoad.Loaded

    private fun NavTab.summary() = "${kind.name}:$label:$route:$badge"

    data class Case(
        val name: String,
        val tabs: List<String>,
        val groups: List<String>,
        val start: String?,
        val admin: Boolean,
        val approvals: ApprovalCount?,
    )

    private val cases =
        listOf(
            Case(
                "owner",
                listOf(
                    "Register:Till:/workspace/till:null",
                    "Approvals:null:/workspace/requests:3",
                    "Module:Stock:/workspace/item:null",
                ),
                listOf(
                    "Headless:null:Orphan page",
                    "Module:Stock:Items",
                    "Module:Sales:Till,Sales Orders,Customers,Day Close",
                    "Settings:null:General Settings",
                ),
                "/workspace/till",
                true,
                ApprovalCount(3, false),
            ),
            Case(
                "cashier",
                listOf("Register:Till:/workspace/till:null"),
                listOf("Module:Sales:Till,Customers"),
                "/workspace/till",
                false,
                null,
            ),
            Case(
                "many_modules",
                listOf(
                    "Approvals:null:/workspace/requests:25+",
                    "Module:Module 01:/workspace/thing_1:null",
                    "Module:Module 02:/workspace/thing_2:null",
                    "Module:Module 03:/workspace/thing_3:null",
                ),
                (1..8).map { "Module:Module 0$it:Thing $it" },
                null,
                true,
                ApprovalCount(25, true),
            ),
            Case("empty", emptyList(), emptyList(), null, false, null),
        )

    @Test fun fixtureCases() {
        cases.forEach { case ->
            val loaded = load(case.name)
            val frame = loaded.frame
            assertFalse(case.name, loaded.fromCache)
            assertEquals(case.name, case.tabs, frame.tabs.map { it.summary() })
            assertEquals(
                case.name,
                case.groups,
                frame.menu.map {
                    "${it.kind}:${it.label}:${it.items.joinToString(",") { i -> i.label }}"
                },
            )
            assertEquals(case.name, case.start, frame.startRoute)
            assertEquals(case.name, case.admin, frame.isAdmin)
            assertEquals(case.name, case.approvals, frame.approvals)
            assertTrue(case.name, frame.tabs.size <= 4)
        }
    }

    @Test fun savedCopyIsUsedOffline() {
        val repo = repository("owner")
        val online = runBlocking { repo.load(scope) } as NavigationLoad.Loaded
        offline = true
        val saved = runBlocking { repo.load(scope) } as NavigationLoad.Loaded
        assertTrue(saved.fromCache)
        assertEquals(online.frame, saved.frame)
    }

    @Test fun aRefusedSessionEndsEvenWhenACopyIsSaved() {
        for (status in listOf(401, 403)) {
            val repo = repository("owner")
            navigationStatus = null
            runBlocking { repo.load(scope) }
            navigationStatus = status
            assertEquals("saved copy, $status", NavigationLoad.SessionEnded, runBlocking { repo.load(scope) })
            val stranger = scope.copy(userId = "x")
            val noCopy = runBlocking { repository("owner").load(stranger) }
            assertEquals("no copy, $status", NavigationLoad.SessionEnded, noCopy)
        }
        navigationStatus = 503
        assertEquals(NavigationLoad.Unavailable, runBlocking { repository("owner").load(scope.copy(userId = "y")) })
    }

    @Test fun nothingSavedAndOfflineIsUnavailable() {
        offline = true
        assertEquals(NavigationLoad.Unavailable, runBlocking { repository("owner").load(scope) })
    }

    @Test fun anotherPersonDoesNotSeeTheSavedCopy() {
        runBlocking { repository("owner").load(scope) }
        offline = true
        assertEquals(NavigationLoad.Unavailable, runBlocking { repository("owner").load(scope.copy(userId = "bob")) })
    }

    @Test fun forbiddenScreenListLeavesNoScreens() {
        manifestStatus = 403
        val frame = load("owner").frame
        assertTrue(frame.menu.none { it.kind == GroupKind.Headless })
        assertEquals(TabKind.Register, frame.tabs.first().kind)
    }
}
