package com.kora.mobile.data

import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.feature.records.FakeRecordRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CreateTargetTest {
    private val scope = Scope("instance", "https://example.test", "shop", "alice")
    private val fake = FakeRecordRepository()

    private fun repository(kind: (String) -> RecordResult<PageKind>): RecordRepository =
        object : RecordRepository by fake {
            override suspend fun pageKind(
                scope: Scope,
                route: String,
            ) = kind(route)
        }

    private fun target(
        repository: RecordRepository,
        route: String,
    ) = runBlocking { repository.createTarget(scope, route) }

    @Test
    fun aListPageOfTypesThePersonMayCreateInNamesThatTypeWhateverTheRouteSays() {
        val expense = repository { RecordResult.Ok(PageKind.List("expense")) }
        assertEquals("expense", target(expense, "/workspace/things"))
        val product = repository { RecordResult.Ok(PageKind.List("product")) }
        assertEquals("product", target(product, "/workspace/anything/else"))
    }

    @Test
    fun aComposedPageOrAnUnknownOneHasNoNewButton() {
        assertNull(target(repository { RecordResult.Ok(PageKind.Composed(JSONObject())) }, "/workspace/a"))
        assertNull(target(repository { RecordResult.NotFound }, "/workspace/b"))
        assertNull(target(repository { RecordResult.Offline }, "/workspace/c"))
    }

    @Test
    fun aTypeThePersonMayNotCreateInOrOwnedByAModuleHasNoNewButton() {
        val closed = JSONObject(fake.schemas.getValue("expense").toString())
        closed.getJSONObject("permissions").put("create", false)
        fake.schemas["closed"] = closed
        assertNull(target(repository { RecordResult.Ok(PageKind.List("closed")) }, "/workspace/closed"))
        val owned = JSONObject(fake.schemas.getValue("expense").toString())
        owned.getJSONObject("doctype").put("module_owner_id", "mod-1")
        fake.schemas["owned"] = owned
        assertNull(target(repository { RecordResult.Ok(PageKind.List("owned")) }, "/workspace/owned"))
    }
}
