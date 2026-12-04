package com.kora.mobile.data

import com.kora.mobile.data.records.PageKind
import com.kora.mobile.data.records.RecordRepository
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.records.RecordAccess
import java.net.URLDecoder

/** What the app frame asks the Engine besides the navigation: where may this person create records? */
interface FrameSources {
    suspend fun navigation(scope: Scope): NavigationLoad

    /**
     * The record type a New button on the page at [route] creates in: the page is a plain list of a type the
     * generic API serves and the person may create in it. Null otherwise, and on any failure.
     */
    suspend fun createTarget(
        scope: Scope,
        route: String,
    ): String?
}

/** [FrameSources] over the navigation repository and the record repository. */
class EngineFrameSources(
    private val navigation: NavigationRepository,
    private val records: RecordRepository,
) : FrameSources {
    override suspend fun navigation(scope: Scope): NavigationLoad = navigation.load(scope)

    override suspend fun createTarget(
        scope: Scope,
        route: String,
    ): String? = records.createTarget(scope, route)

    internal companion object {
        private const val PREFIX = "/workspace/"

        /** The record-type name in a page route `/workspace/<name>`; null for the home route or a deeper path. */
        fun resourceOf(route: String): String? {
            if (!route.startsWith(PREFIX)) return null
            val name = route.removePrefix(PREFIX).trim('/')
            if (name.isEmpty() || name.contains('/')) return null
            return URLDecoder.decode(name.replace("+", "%2B"), "UTF-8")
        }
    }
}

/** The type a New button on the page at [route] creates in; see [FrameSources.createTarget]. */
internal suspend fun RecordRepository.createTarget(
    scope: Scope,
    route: String,
): String? {
    val listed = (pageKind(scope, route) as? RecordResult.Ok)?.value as? PageKind.List ?: return null
    val type = (schema(scope, listed.type) as? RecordResult.Ok)?.value ?: return null
    return listed.type.takeIf { type.permissions.create && type.access == RecordAccess.Generic }
}
