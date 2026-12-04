package com.kora.mobile.data

import android.content.Context
import com.kora.mobile.core.config.InstanceStore
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.domain.model.InstanceConfig
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import org.json.JSONArray
import org.json.JSONObject

/** The person signed in to a workspace, as the Engine reports them. */
data class SessionUser(
    val name: String,
    val email: String,
    val fullName: String,
    val roles: List<String> = emptyList(),
)

/** Where sign-in stands. [Preparing] means Cloud is still setting the workspace up; sign in again to retry. */
sealed interface SessionState {
    data object SignedOut : SessionState

    data object Opening : SessionState

    data object Preparing : SessionState

    data class SignedIn(
        val scope: Scope,
        val user: SessionUser,
    ) : SessionState

    data class Failed(
        val reason: SignInFailure,
    ) : SessionState
}

/**
 * The workspace the app talks to. Only the tenant changes after sign-in; the Engine address is fixed by the build.
 * Like Studio, which calls `/s/<tenant>` on the Engine's own origin, the tenant is Cloud's `tenant_id` (its
 * `hostname` only when there is no id) and the Engine is reached by path on that one origin.
 */
interface WorkspaceInstances {
    fun current(): InstanceConfig?

    fun open(tenant: String): InstanceConfig
}

/**
 * The person Zana-account sign-in last opened, and the workspace instance it opened them in.
 * Memory written by anything else (the old app) has no [instanceId] and is never restored.
 */
data class RememberedSession(
    val user: SessionUser,
    val instanceId: String,
)

/** What the app remembers between launches so a person stays signed in. Never holds a password. */
interface SessionMemory {
    fun load(): RememberedSession?

    fun save(session: RememberedSession)

    /** Forgets the remembered person. Touches only this memory's own keys. */
    fun clear()
}

class StoredWorkspaceInstances(
    private val store: InstanceStore,
    private val engineOrigin: String,
) : WorkspaceInstances {
    override fun current(): InstanceConfig? = store.current().takeIf { !it.siteRef.isNullOrBlank() }

    override fun open(tenant: String): InstanceConfig = store.save(engineOrigin, tenant, WORKSPACE_LABEL)

    private companion object {
        const val WORKSPACE_LABEL = "Zana"
    }
}

class PreferencesSessionMemory(
    context: Context,
) : SessionMemory {
    private val prefs = context.getSharedPreferences("kora_session", Context.MODE_PRIVATE)

    override fun load(): RememberedSession? {
        val name = prefs.getString(KEY_USER, null) ?: return null
        val instanceId = prefs.getString(KEY_INSTANCE, null)
        if (instanceId == null) {
            // A person the old app remembered: not a Zana sign-in, so forget them.
            clear()
            return null
        }
        val user =
            SessionUser(
                name,
                prefs.getString(KEY_EMAIL, "").orEmpty(),
                prefs.getString(KEY_FULL_NAME, "").orEmpty(),
            )
        return RememberedSession(user, instanceId)
    }

    override fun save(session: RememberedSession) {
        prefs
            .edit()
            .putString(KEY_USER, session.user.name)
            .putString(KEY_EMAIL, session.user.email)
            .putString(KEY_FULL_NAME, session.user.fullName)
            .putString(KEY_INSTANCE, session.instanceId)
            .apply()
    }

    override fun clear() {
        // The same file holds the active workspace for background sync (active_scope...): leave it alone.
        prefs
            .edit()
            .remove(KEY_USER)
            .remove(KEY_EMAIL)
            .remove(KEY_FULL_NAME)
            .remove(KEY_INSTANCE)
            .apply()
    }

    private companion object {
        const val KEY_USER = "last_user"
        const val KEY_EMAIL = "last_email"
        const val KEY_FULL_NAME = "last_full_name"
        const val KEY_INSTANCE = "last_instance"
    }
}

/**
 * Signs in with a Zana account: Cloud email and password, then the one-time code on the workspace's Engine.
 * Signing out ends the Engine session only; the offline queue is stored per workspace and is never touched here.
 */
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_SERVER_ERROR = 500

class SessionRepository(
    private val cloud: CloudAuthClient,
    private val engine: KoraHttpClient,
    private val instances: WorkspaceInstances,
    private val memory: SessionMemory,
) {
    private val mutableState = MutableStateFlow<SessionState>(SessionState.SignedOut)
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /**
     * Brings back the last signed-in person without the network; the Engine decides later if the session still
     * holds. Only a person opened by Zana-account sign-in in the current workspace instance comes back: anything
     * else (the old app's data) is forgotten and the person signs in again. The offline queue is never touched.
     */
    fun restore() {
        if (mutableState.value != SessionState.SignedOut) return
        val remembered = memory.load() ?: return
        val instance = instances.current()
        if (instance == null || instance.id != remembered.instanceId) {
            memory.clear()
            return
        }
        mutableState.value = SessionState.SignedIn(userScope(instance, remembered.user.name), remembered.user)
    }

    suspend fun signIn(
        email: String,
        password: String,
    ) {
        if (mutableState.getAndUpdate { SessionState.Opening } == SessionState.Opening) return
        try {
            mutableState.value =
                when (val result = cloud.signIn(email, password)) {
                    is CloudSignInResult.Ready -> openWorkspace(result)
                    CloudSignInResult.Provisioning -> SessionState.Preparing
                    is CloudSignInResult.Refused -> SessionState.Failed(result.reason)
                }
        } catch (cancelled: CancellationException) {
            mutableState.value = SessionState.SignedOut
            throw cancelled
        }
    }

    suspend fun signOut() {
        val current = mutableState.value as? SessionState.SignedIn
        mutableState.value = SessionState.SignedOut
        memory.clear()
        if (current == null) return
        try {
            engine.post(current.scope, "/api/auth/logout")
        } catch (_: KoraError) {
            // The Engine could not be told (offline).
            // The cookies are dropped below, so this phone is signed out either way.
        }
        engine.clearSession(current.scope)
    }

    private suspend fun openWorkspace(ready: CloudSignInResult.Ready): SessionState {
        val instance = openInstance(ready.tenant) ?: return SessionState.Failed(SignInFailure.Unexpected)
        val anonymous = Scope(instance.id, instance.origin, instance.siteRef, "")
        val reply =
            try {
                engine.post(anonymous, "/api/auth/cloud/handoff", JSONObject().put("code", ready.handoffCode))
            } catch (error: KoraError) {
                engine.clearSession(anonymous)
                return SessionState.Failed(failureOf(error))
            }
        val user = (reply as? JSONObject)?.let(::userOf)
        return if (user == null) {
            engine.clearSession(anonymous)
            SessionState.Failed(SignInFailure.Unexpected)
        } else {
            val scope = userScope(instance, user.name)
            engine.bindAnonymousSession(anonymous, scope)
            memory.save(RememberedSession(user, instance.id))
            SessionState.SignedIn(scope, user)
        }
    }

    private fun openInstance(tenant: String): InstanceConfig? =
        try {
            instances.open(tenant)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun userScope(
        instance: InstanceConfig,
        userName: String,
    ) = Scope(instance.id, instance.origin, instance.siteRef, userName)

    private fun failureOf(error: KoraError): SignInFailure =
        when {
            error.code == "network_error" -> SignInFailure.Offline
            error.status == HTTP_TOO_MANY_REQUESTS || (error.status ?: 0) >= HTTP_SERVER_ERROR ->
                SignInFailure.Unavailable
            else -> SignInFailure.Unexpected
        }

    private fun userOf(json: JSONObject): SessionUser? {
        val name = json.optString("name").takeIf(String::isNotBlank) ?: return null
        val roles = json.optJSONArray("roles")?.let(::strings).orEmpty()
        return SessionUser(name, json.optString("email"), json.optString("full_name"), roles)
    }

    private fun strings(array: JSONArray): List<String> = (0 until array.length()).map { array.optString(it) }
}
