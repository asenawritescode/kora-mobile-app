package com.kora.mobile.feature.records

import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.Scope

/** What a page route turned out to be. */
internal sealed interface PageLoad {
    data object Loading : PageLoad

    data class Open(
        val kind: PageKind,
    ) : PageLoad

    /** The Engine says there is no page here the phone can show. */
    data object NotYet : PageLoad

    data object Refused : PageLoad

    data object Failed : PageLoad
}

/**
 * A route that names a type is a list only when the Engine knows the type: a 404 on its schema means the route is a
 * system page or something else that is not a record type, and the phone has no screen for it yet.
 */
internal suspend fun loadPage(
    repository: RecordRepository,
    scope: Scope,
    route: String,
): PageLoad =
    when (val kind = repository.pageKind(scope, route)) {
        is RecordResult.Ok ->
            when {
                kind.value !is PageKind.List -> PageLoad.NotYet
                repository.schema(scope, kind.value.type) is RecordResult.NotFound -> PageLoad.NotYet
                else -> PageLoad.Open(kind.value)
            }
        RecordResult.NotFound -> PageLoad.NotYet
        is RecordResult.Refused -> PageLoad.Refused
        else -> PageLoad.Failed
    }
