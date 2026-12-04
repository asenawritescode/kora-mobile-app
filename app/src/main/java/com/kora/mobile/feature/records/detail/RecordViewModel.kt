package com.kora.mobile.feature.records.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.feature.records.CurrencySupplier
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

/**
 * Reads one record of [type] named [name] for the workspace [scope]: the record type, the record, the child types
 * of its tables and one label per distinct linked value. Nothing here names a record type or a field.
 */
class RecordViewModel(
    private val scope: Scope,
    private val type: String,
    private val name: String,
    private val repository: RecordRepository,
    private val currency: CurrencySupplier = CurrencySupplier { Currency.PLAIN },
    private val locale: Locale = Locale.getDefault(),
) : ViewModel() {
    private val mutable = MutableStateFlow(RecordUiState())
    val state: StateFlow<RecordUiState> = mutable.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        job?.cancel()
        mutable.value = RecordUiState(typeLabel = mutable.value.typeLabel)
        job =
            viewModelScope.launch {
                val schema = repository.schema(scope, type)
                val row = if (schema is RecordResult.Ok) repository.get(scope, type, name) else null
                when {
                    schema !is RecordResult.Ok -> fail(schema)
                    row !is RecordResult.Ok -> fail(checkNotNull(row))
                    else -> mutable.value = build(schema.value, row.value)
                }
            }
    }

    private fun fail(result: RecordResult<*>) {
        val body =
            when (result) {
                is RecordResult.Offline -> RecordBody.Offline
                is RecordResult.Refused -> RecordBody.Refused
                is RecordResult.NotFound -> RecordBody.NotFound
                else -> RecordBody.Failed
            }
        mutable.value = mutable.value.copy(body = body)
    }

    private suspend fun build(
        schema: RecordType,
        row: JSONObject,
    ): RecordUiState {
        val values = buildMap { row.keys().forEach { key -> put(key, row.valueOrNull(key)) } }
        val visible = schema.fields.filter { !FormRules.isLayout(it) && FormRules.visible(it, values) }
        val children = childTypes(visible)
        val lookup = linkLookup(row, visible, children)
        return RecordPageBuilder(currency.currency(), locale, lookup).build(schema, row, children)
    }

    /** Each table field's child type, read once per distinct type. */
    private suspend fun childTypes(fields: List<FieldSchema>): Map<String, RecordType> {
        val targets = fields.filter { it.fieldtype == TABLE }.mapNotNull { it.options?.takeIf(String::isNotBlank) }
        return coroutineScope {
            targets
                .distinct()
                .map { target -> async { typeOf(target)?.let { target to it } } }
                .awaitAll()
                .filterNotNull()
                .toMap()
        }
    }

    /** One read per distinct (target, value) pair among the Link fields of the record and of its child rows. */
    private suspend fun linkLookup(
        row: JSONObject,
        fields: List<FieldSchema>,
        children: Map<String, RecordType>,
    ): LinkLookup {
        val wanted = linkValuesOf(row, fields).toMutableSet()
        for (table in fields.filter { it.fieldtype == TABLE }) {
            val child = children[table.options] ?: continue
            childRowsOf(row, table.fieldname).forEach { wanted += linkValuesOf(it, child.fields) }
        }
        val reads =
            coroutineScope {
                wanted.map { key -> async { key to read(key.first, key.second) } }.awaitAll()
            }
        return LinkLookup(
            labels = reads.mapNotNull { (key, read) -> read.label?.let { key to it } }.toMap(),
            refused = reads.filter { it.second.refused }.map { it.first }.toSet(),
        )
    }

    private suspend fun typeOf(target: String): RecordType? =
        (repository.schema(scope, target) as? RecordResult.Ok)?.value

    /** The label of a linked record, and whether the person is refused the type or the record. */
    private suspend fun read(
        target: String,
        value: String,
    ): LinkRead {
        val found = repository.schema(scope, target)
        val schema = (found as? RecordResult.Ok)?.value ?: return LinkRead(null, found is RecordResult.Refused)
        val resource = schema.resourceName.ifBlank { target }
        val linked = repository.get(scope, resource, value)
        val record = (linked as? RecordResult.Ok)?.value
        val label = record?.valueOrNull(schema.titleField)?.toString()?.takeIf(String::isNotBlank)
        return LinkRead(label, linked is RecordResult.Refused)
    }

    private data class LinkRead(
        val label: String?,
        val refused: Boolean,
    )
}
