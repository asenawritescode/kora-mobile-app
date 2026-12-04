package com.kora.mobile.data

import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.domain.model.Scope
import org.json.JSONObject
import java.net.URLDecoder

/** What the app frame asks the Engine besides the navigation: may this person create records on a page? */
interface FrameSources {
    suspend fun navigation(scope: Scope): NavigationLoad

    /** True only when the Engine's schema for the page at [route] says the person may create. Any failure is false. */
    suspend fun canCreate(
        scope: Scope,
        route: String,
    ): Boolean
}

/** [FrameSources] over the navigation repository and the Engine's record-type schema. */
class EngineFrameSources(
    private val navigation: NavigationRepository,
    private val http: KoraHttpClient,
) : FrameSources {
    override suspend fun navigation(scope: Scope): NavigationLoad = navigation.load(scope)

    @Suppress("TooGenericExceptionCaught")
    override suspend fun canCreate(
        scope: Scope,
        route: String,
    ): Boolean {
        val resource = resourceOf(route) ?: return false
        return try {
            val schema = http.get(scope, "$SCHEMA_PATH/$resource") as? JSONObject
            schema?.optJSONObject("permissions")?.optBoolean("create") == true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    internal companion object {
        private const val SCHEMA_PATH = "/api/v1/system/doctype"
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
