package com.kora.mobile.feature.records.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kora.mobile.data.offline.FormPayloadSerializer
import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.UpdateRequest
import com.kora.mobile.data.records.valueOrNull
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.FieldCheck
import com.kora.mobile.domain.records.FormRules
import com.kora.mobile.domain.records.RecordType
import com.kora.mobile.domain.records.SaveFailure
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Clock
import java.time.ZonedDateTime
import java.util.UUID

/** Which record the form opens: a [type] to create in, or a [type] and the [name] of the record to edit. */
data class FormTarget(
    val scope: Scope,
    val type: String,
    val name: String? = null,
)

/** What the form talks to. Fits fakes in tests. */
class FormServices(
    val repository: RecordRepository,
    val links: LinkSource,
    val online: Flow<Boolean>,
    val clock: Clock = Clock.systemDefaultZone(),
    val newKey: () -> String = { UUID.randomUUID().toString() },
)

/**
 * Create and edit state for one record, with every way a save can end and no UI. Typed values and the idempotency
 * key live in [saved] so they survive the process being killed; nothing is sent while the phone is offline.
 */
class RecordFormViewModel(
    private val target: FormTarget,
    private val services: FormServices,
    private val saved: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val mutable = MutableStateFlow(RecordFormUiState(recordName = target.name))
    val state: StateFlow<RecordFormUiState> = mutable.asStateFlow()

    private val savedNames = Channel<String>(Channel.BUFFERED)

    /** The name of the record once a save went through, once per save. */
    val savedName: Flow<String> = savedNames.receiveAsFlow()

    private var version = ""
    private var baseline: Map<String, Any?> = emptyMap()

    init {
        viewModelScope.launch { services.online.collect { online -> mutable.update { it.copy(offline = !online) } } }
        load()
    }

    /** Drops the typed edits and the idempotency key and reads the record anew: the answer to a conflict. */
    fun reload() {
        saved[VALUES] = null
        saved[KEY] = null
        load()
    }

    /** Opens the form (again, after it failed to open); typed values that survived are put back. */
    fun load() {
        mutable.update { it.copy(load = FormLoad.Loading, notice = null) }
        viewModelScope.launch { open() }
    }

    private suspend fun open() {
        val scope = target.scope
        val type =
            when (val found = services.repository.schema(scope, target.type)) {
                is RecordResult.Ok -> found.value
                else -> return mutable.update { it.copy(load = found.toLoad()) }
            }
        val children = childTypesOf(type, services.repository, scope)
        val record = target.name?.let { services.repository.get(scope, type.writeName(target.type), it) }
        if (record != null && record !is RecordResult.Ok) return mutable.update { it.copy(load = record.toLoad()) }
        val row = (record as? RecordResult.Ok)?.value
        version = row?.valueOrNull(VERSION)?.toString().orEmpty()
        val now = ZonedDateTime.now(services.clock)
        val start = row?.let(FieldValues::fromJson) ?: FormRules.initialValues(type.fields, now)
        baseline = start
        val values = start + typedValues(saved.get<String>(VALUES))
        mutable.update {
            val opened =
                it.copy(
                    load = FormLoad.Ready,
                    type = type,
                    childTypes = children,
                    values = values,
                    dirty = values != start,
                )
            opened.withoutProblems()
        }
        resolveLabels(type, values)
    }

    private suspend fun resolveLabels(
        type: RecordType,
        values: Map<String, Any?>,
    ) {
        val linked = type.fields.filter { it.fieldtype == "Link" || it.fieldtype == "User" }
        for (field in linked) {
            val name = values[field.fieldname]?.toString().orEmpty()
            val label = name.takeIf { it.isNotBlank() }?.let { services.links.fetch(field, it)?.label }
            if (label != null) mutable.update { it.copy(linkLabels = it.linkLabels + (field.fieldname to label)) }
        }
    }

    /** A field was typed into. Its own sentence goes away; a changed form needs a new idempotency key. */
    fun onChange(
        fieldname: String,
        value: Any?,
    ) {
        saved[KEY] = null
        mutable.update {
            val values = it.values + (fieldname to value)
            it.copy(
                values = values,
                issues = it.issues - fieldname,
                tableIssues = it.tableIssues - fieldname,
                notice = null,
                dirty = values != baseline,
            )
        }
        keepTyped()
    }

    /** A record was picked in a Link or User field (or null: cleared). Fields linked to it are filled from it. */
    fun onLinkPicked(
        field: FieldSchema,
        picked: LinkOption?,
    ) {
        onChange(field.fieldname, picked?.name)
        mutable.update {
            val labels = it.linkLabels - field.fieldname
            it.copy(linkLabels = if (picked == null) labels else labels + (field.fieldname to picked.label))
        }
        if (picked != null) viewModelScope.launch { fill(field, picked.name) }
    }

    private suspend fun fill(
        field: FieldSchema,
        name: String,
    ) {
        val type = mutable.value.type ?: return
        val dependants = type.fields.filter { it.linkedField?.substringBefore('.') == field.fieldname }
        if (dependants.isEmpty()) return
        val record = services.links.fetch(field, name) ?: return
        for (dependant in dependants) {
            val source = dependant.linkedField?.substringAfter('.').orEmpty()
            if (record.values.containsKey(source)) onChange(dependant.fieldname, record.values[source])
        }
    }

    /** Checks, then sends. Offline, unsupported, or not allowed: nothing is sent. */
    fun save() {
        val now = mutable.value
        val type = now.type
        if (type == null || !now.canSave) return
        val problems = FieldCheck.check(type.fields, now.values)
        if (problems.isNotEmpty()) {
            val issues = problems.mapValues { (_, problem) -> FieldIssue.Checked(problem) }
            mutable.update { it.withoutProblems().copy(issues = issues, refusedSaves = it.refusedSaves + 1) }
            return
        }
        mutable.update { it.withoutProblems().copy(saving = true, notice = null) }
        viewModelScope.launch { send(type, now) }
    }

    private suspend fun send(
        type: RecordType,
        now: RecordFormUiState,
    ) {
        val childSchemas = now.childTypes.mapValues { it.value.fields }
        val body = FormPayloadSerializer.serialize(type.fields, now.values, childSchemas, isNew = now.isNew)
        val key = saved.get<String>(KEY) ?: services.newKey().also { saved[KEY] = it }
        val repository = services.repository
        val writeName = type.writeName(target.type)
        val result =
            if (now.isNew) {
                repository.create(target.scope, writeName, body, key)
            } else {
                val request = UpdateRequest(writeName, checkNotNull(now.recordName), body, version, key)
                repository.update(target.scope, request)
            }
        val failure = (result as? RecordResult.Invalid)?.let { SaveFailure.from(it.error, type) }
        if (result !is RecordResult.Offline && result !is RecordResult.Failed) saved[KEY] = null
        mutable.update { it.afterSave(result, failure) }
        if (result is RecordResult.Ok) {
            saved[VALUES] = null
            savedNames.send(result.value.optString("name").ifBlank { now.recordName.orEmpty() })
        }
    }

    private fun keepTyped() {
        val values = mutable.value.values
        saved[VALUES] = if (values == baseline) null else JSONObject(values).toString()
    }

    private companion object {
        const val VERSION = "_version"
        const val KEY = "idempotency_key"
        const val VALUES = "typed_values"
    }
}

/** The name a write goes to: the record type's resource name, or the name the form was opened with. */
private fun RecordType.writeName(opened: String): String = resourceName.ifBlank { opened }

private fun RecordResult<*>.toLoad(): FormLoad =
    when (this) {
        is RecordResult.Offline -> FormLoad.Offline
        is RecordResult.Refused -> FormLoad.Refused
        is RecordResult.NotFound -> FormLoad.NotFound
        else -> FormLoad.Failed
    }

/** The child record types of the Table fields of [type], by the name the Table field gives them. */
private suspend fun childTypesOf(
    type: RecordType,
    repository: RecordRepository,
    scope: Scope,
): Map<String, RecordType> =
    buildMap {
        for (field in type.fields) {
            val child = field.options?.takeIf { field.fieldtype == "Table" && it.isNotBlank() } ?: continue
            (repository.schema(scope, child) as? RecordResult.Ok)?.let { put(child, it.value) }
        }
    }

/** The values typed before the process was killed, put back; nothing when there are none. */
private fun typedValues(json: String?): Map<String, Any?> {
    if (json == null) return emptyMap()
    return runCatching { FieldValues.fromJson(JSONObject(json)) }.getOrDefault(emptyMap())
}
