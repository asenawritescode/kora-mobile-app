package com.kora.mobile.feature.records

import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.RecordQuery
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.UpdateRequest
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.RecordTypeDecoder
import org.json.JSONObject
import org.json.JSONTokener

/** Reads a real Engine answer saved in `resources/records/`. */
internal fun fixture(path: String): JSONObject {
    val text = checkNotNull(RecordFixtures::class.java.getResource("/records/$path")) { "missing $path" }.readText()
    return JSONTokener(text).nextValue() as JSONObject
}

private object RecordFixtures

/** The two fixture record types of different shape, and what the Engine answers for them. */
internal enum class Shape(
    val type: String,
    private val folder: String,
) {
    Flat("expense", "a"),
    WithTable("product", "b"),
    ;

    fun schema(): JSONObject = fixture("$folder/schema.json").getJSONObject("data")

    fun list(): JSONObject = fixture("$folder/list.json")

    fun record(): JSONObject = fixture("$folder/record.json").getJSONObject("data")
}

/** A [RecordRepository] that answers from fixtures and records what it was asked. Each answer can be replaced. */
internal class FakeRecordRepository : RecordRepository {
    val schemas =
        mutableMapOf(
            "expense" to Shape.Flat.schema(),
            "product" to Shape.WithTable.schema(),
            "Product Price" to fixture("b/child-schema.json").getJSONObject("data"),
            "Currency" to fixture("link-target-schema.json").getJSONObject("data"),
        )
    val listCalls = mutableListOf<RecordQuery>()
    val getCalls = mutableListOf<Pair<String, String>>()
    var schemaFailure: RecordResult<Nothing>? = null
    var listAnswer: (String, RecordQuery) -> RecordResult<RecordPage> =
        { _, _ -> RecordResult.Ok(RecordPage(emptyList(), 0, false)) }
    val records = mutableMapOf<Pair<String, String>, JSONObject>()
    var getFailure: RecordResult<Nothing>? = null

    override suspend fun schema(
        scope: Scope,
        type: String,
    ): RecordResult<RecordType> {
        schemaFailure?.let { return it }
        val found = schemas[type] ?: return RecordResult.NotFound
        return RecordResult.Ok(RecordTypeDecoder.decode(found))
    }

    override suspend fun list(
        scope: Scope,
        type: String,
        query: RecordQuery,
    ): RecordResult<RecordPage> {
        listCalls += query
        return listAnswer(type, query)
    }

    override suspend fun get(
        scope: Scope,
        type: String,
        name: String,
    ): RecordResult<JSONObject> {
        getCalls += type to name
        getFailure?.let { return it }
        return records[type to name]?.let { RecordResult.Ok(it) } ?: RecordResult.NotFound
    }

    override suspend fun pageKind(
        scope: Scope,
        route: String,
    ): RecordResult<PageKind> = RecordResult.NotFound

    override suspend fun create(
        scope: Scope,
        type: String,
        body: JSONObject,
        idempotencyKey: String,
    ): RecordResult<JSONObject> = RecordResult.NotFound

    override suspend fun update(
        scope: Scope,
        request: UpdateRequest,
    ): RecordResult<JSONObject> = RecordResult.NotFound

    override suspend fun searchLinks(
        scope: Scope,
        target: String,
        term: String,
    ): RecordResult<List<LinkOption>> = RecordResult.Ok(emptyList())
}
