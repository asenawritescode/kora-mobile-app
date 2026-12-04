package com.kora.mobile.feature.records.form

import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordPage
import com.kora.mobile.data.records.RecordQuery
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.UpdateRequest
import com.kora.mobile.domain.model.FieldFailure
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.RecordTypeDecoder
import org.json.JSONObject
import org.json.JSONTokener

/** The captured Engine answers of `resources/records/`, read for the form tests. */
internal object FormFixtures {
    val scope = Scope("instance", "https://example.test", "shop", "alice")

    fun json(path: String): JSONObject {
        val text = checkNotNull(javaClass.getResource("/records/$path")) { "missing records/$path" }.readText()
        return JSONTokener(text).nextValue() as JSONObject
    }

    fun type(path: String): RecordType = RecordTypeDecoder.decode(json(path))

    /** A flat type with many field types, and a type with a child table and a photo. */
    val flat: RecordType get() = type("a/schema.json")
    val withRows: RecordType get() = type("b/schema.json")
    val rowType: RecordType get() = type("b/child-schema.json")

    fun record(path: String): JSONObject = json(path).getJSONObject("data")

    /** The Engine's validation answer as the error the HTTP client raises for it. */
    fun invalid(path: String): RecordResult.Invalid {
        val error = json(path).getJSONObject("error")
        val rows = error.getJSONObject("details").getJSONArray("fields")
        val fields =
            (0 until rows.length()).map {
                val row = rows.getJSONObject(it)
                FieldFailure(
                    doctype = row.optString("doctype"),
                    field = row.optString("field"),
                    message = row.optString("message"),
                    type = row.optString("type"),
                )
            }
        val failure = KoraError(error.getString("code"), error.getString("message"), 400, null, false, fields)
        return RecordResult.Invalid(failure)
    }
}

/** A scripted [RecordRepository]: every call is recorded and answered with what the test set. */
internal class FakeFormRepository(
    var types: Map<String, RecordType> = mapOf("expense" to FormFixtures.flat, "Product Price" to FormFixtures.rowType),
) : RecordRepository {
    var record: RecordResult<JSONObject> = RecordResult.NotFound
    var createResult: RecordResult<JSONObject> = RecordResult.Ok(JSONObject().put("name", "EXPE-0009"))
    var updateResult: RecordResult<JSONObject> = RecordResult.Ok(JSONObject().put("name", "EXPE-0001"))
    val creates = mutableListOf<Triple<String, JSONObject, String>>()
    val updates = mutableListOf<UpdateRequest>()
    var schemaCalls = 0

    override suspend fun schema(
        scope: Scope,
        type: String,
    ): RecordResult<RecordType> {
        schemaCalls++
        return types[type]?.let { RecordResult.Ok(it) } ?: RecordResult.NotFound
    }

    override suspend fun pageKind(
        scope: Scope,
        route: String,
    ): RecordResult<PageKind> = RecordResult.NotFound

    override suspend fun list(
        scope: Scope,
        type: String,
        query: RecordQuery,
    ): RecordResult<RecordPage> = RecordResult.Ok(RecordPage(emptyList(), 0, false))

    override suspend fun get(
        scope: Scope,
        type: String,
        name: String,
    ): RecordResult<JSONObject> = record

    override suspend fun create(
        scope: Scope,
        type: String,
        body: JSONObject,
        idempotencyKey: String,
    ): RecordResult<JSONObject> {
        creates += Triple(type, body, idempotencyKey)
        return createResult
    }

    override suspend fun update(
        scope: Scope,
        request: UpdateRequest,
    ): RecordResult<JSONObject> {
        updates += request
        return updateResult
    }

    override suspend fun searchLinks(
        scope: Scope,
        target: String,
        term: String,
    ): RecordResult<List<LinkOption>> = RecordResult.Ok(emptyList())
}

/** A [LinkSource] with a fixed answer; [fetched] says what choosing a record fills. */
internal class FakeLinkSource(
    var options: RecordResult<List<LinkOption>> = RecordResult.Ok(emptyList()),
    var fetched: Map<String, LinkedRecord> = emptyMap(),
) : LinkSource {
    val searches = mutableListOf<String>()

    override suspend fun search(
        field: FieldSchema,
        term: String,
    ): RecordResult<List<LinkOption>> {
        searches += term
        return options
    }

    override suspend fun fetch(
        field: FieldSchema,
        name: String,
    ): LinkedRecord? = fetched[name]
}
