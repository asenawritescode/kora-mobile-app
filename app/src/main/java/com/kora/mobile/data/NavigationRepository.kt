package com.kora.mobile.data

import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.ApprovalCount
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.ModuleSource
import com.kora.mobile.domain.NavigationInput
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.PageSource
import com.kora.mobile.domain.ScreenSource
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** What the frame gets: a model, or nothing when the Engine is unreachable and no copy is saved. */
sealed interface NavigationLoad {
    /** [fromCache] is true when the navigation came from the saved copy, not the Engine. */
    data class Loaded(
        val frame: FrameModel,
        val fromCache: Boolean,
    ) : NavigationLoad

    data object Unavailable : NavigationLoad

    /** The Engine refused the session (401 or 403): the person is no longer signed in there. */
    data object SessionEnded : NavigationLoad
}

/** One read of an Engine path; the HTTP client's `get` fits. */
fun interface EngineReader {
    suspend fun get(
        scope: Scope,
        path: String,
        query: Map<String, String>,
    ): Any
}

/**
 * Reads the navigation, the screen list (administrators) and the waiting approvals (when supported), keeps the last
 * good answer of each in the encrypted local store, and builds the [FrameModel]. Offline it uses the saved copy.
 */
class NavigationRepository(
    private val dao: LocalDao,
    private val vault: PayloadCipher,
    private val reader: EngineReader,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    constructor(http: KoraHttpClient, db: KoraDatabase, vault: PayloadCipher) :
        this(db.localDao, vault, { scope, path, query -> http.get(scope, path, query) })

    suspend fun load(scope: Scope): NavigationLoad {
        val navigation =
            try {
                fetchOrSaved(scope, NAVIGATION_KEY, NAVIGATION_PATH, emptyMap(), endsOnRefusal = true)
            } catch (_: SessionRefused) {
                return NavigationLoad.SessionEnded
            }
        val root = navigation?.value as? JSONObject ?: return NavigationLoad.Unavailable
        val isAdmin = (root.optJSONArray("admin_capabilities")?.length() ?: 0) > 0
        val supportsApprovals = root.optJSONArray("supported_capabilities").strings().contains(APPROVALS_CAPABILITY)
        val manifests =
            if (isAdmin) {
                fetchOrSaved(
                    scope,
                    MANIFESTS_KEY,
                    MANIFESTS_PATH,
                    emptyMap(),
                    emptyOn = FORBIDDEN,
                )?.value
            } else {
                null
            }
        val inbox =
            if (supportsApprovals) {
                fetchOrSaved(
                    scope,
                    APPROVALS_KEY,
                    APPROVALS_PATH,
                    APPROVALS_QUERY,
                )?.value
            } else {
                null
            }
        val input =
            NavigationInput(
                modules = root.optJSONArray("modules").objects().map(::module),
                views = root.optJSONArray("views").objects().map { screen(it, layoutKey = "type") },
                manifests = (manifests as? JSONArray).objects().map { screen(it, layoutKey = "layout") },
                isAdmin = isAdmin,
                supportsApprovals = supportsApprovals,
                approvals =
                    (inbox as? JSONObject)?.let {
                        ApprovalCount(
                            it.optJSONArray("items")?.length() ?: 0,
                            !it.isNull("next_cursor") && it.optString("next_cursor").isNotEmpty(),
                        )
                    },
            )
        return NavigationLoad.Loaded(NavigationModel.build(input), navigation.fromCache)
    }

    /** The Engine answered 401 or 403 to the navigation: the saved copy must not hide that. */
    private class SessionRefused : Exception()

    private class Read(
        val value: Any,
        val fromCache: Boolean,
    )

    /**
     * Network first; on any failure the saved copy; null when there is neither
     * (or [emptyOn] says "nothing to show").
     * Any failure, not only a network error, falls back to the saved copy: the frame has to open offline.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun fetchOrSaved(
        scope: Scope,
        key: String,
        path: String,
        query: Map<String, String>,
        emptyOn: Int? = null,
        endsOnRefusal: Boolean = false,
    ): Read? =
        try {
            val value = reader.get(scope, path, query)
            dao.putEntry(LocalEntry(scope.key, key, vault.encrypt(value.toString()), clock(), CATEGORY))
            Read(value, fromCache = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (endsOnRefusal && (error as? KoraError)?.status in REFUSED) throw SessionRefused()
            if (emptyOn != null && (error as? KoraError)?.status == emptyOn) null else savedCopy(scope, key)
        }

    private suspend fun savedCopy(
        scope: Scope,
        key: String,
    ): Read? {
        val saved = dao.getEntry(scope.key, key)?.let { vault.decrypt(it.encryptedPayload) } ?: return null
        return runCatching { JSONTokener(saved).nextValue() }.getOrNull()?.let { Read(it, fromCache = true) }
    }

    private fun module(json: JSONObject) =
        ModuleSource(
            module = json.optString("module"),
            label = json.optString("label"),
            pages = json.optJSONArray("doctypes").objects().map(::page),
            order = json.optIntOrNull("order"),
            icon = json.optStringOrNull("icon"),
        )

    private fun page(json: JSONObject) =
        PageSource(
            name = json.optString("name"),
            resourceName = json.optString("resource_name"),
            label = json.optString("label"),
            icon = json.optStringOrNull("icon"),
            isChild = json.optBoolean("is_child"),
            sortOrder = json.optIntOrNull("sort_order"),
            showInSidebar = json.optBoolean("show_in_sidebar", true),
            isSetup = json.optBoolean("is_setup"),
        )

    private fun screen(
        json: JSONObject,
        layoutKey: String,
    ) = ScreenSource(
        name = json.optString("name"),
        label = json.optString("label"),
        route = json.optString("route"),
        layout = json.optString(layoutKey),
        module = json.optString("module"),
        icon = json.optStringOrNull("icon"),
        status = json.optStringOrNull("status"),
        purpose = json.optStringOrNull("purpose"),
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) {
            null
        } else {
            optString(key).ifEmpty {
                null
            }
        }

    private fun JSONObject.optIntOrNull(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this ==
            null
        ) {
            emptyList()
        } else {
            (0 until length()).mapNotNull { optJSONObject(it) }
        }

    private fun JSONArray?.strings(): List<String> =
        if (this ==
            null
        ) {
            emptyList()
        } else {
            (0 until length()).map { optString(it) }
        }

    private companion object {
        const val CATEGORY = "navigation"
        const val NAVIGATION_KEY = "frame:navigation"
        const val MANIFESTS_KEY = "frame:page-manifests"
        const val APPROVALS_KEY = "frame:approvals"
        const val NAVIGATION_PATH = "/api/v1/system/navigation"
        const val MANIFESTS_PATH = "/api/v1/system/page-manifests"
        const val APPROVALS_PATH = "/api/v2/requests"
        val APPROVALS_QUERY =
            mapOf(
                "view" to "needs_action",
                "kind" to "approval",
                "limit" to "25",
                "overdue_only" to "false",
            )
        const val APPROVALS_CAPABILITY = "requests.inbox.v2"
        const val FORBIDDEN = 403
        val REFUSED = setOf(401, FORBIDDEN)
    }
}
