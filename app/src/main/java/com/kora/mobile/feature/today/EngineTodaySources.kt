package com.kora.mobile.feature.today

import com.kora.mobile.data.AttentionLoad
import com.kora.mobile.data.AttentionRepository
import com.kora.mobile.data.NavigationLoad
import com.kora.mobile.data.NavigationRepository
import com.kora.mobile.data.WorkspaceRepository
import com.kora.mobile.domain.model.Scope
import org.json.JSONArray

/** [TodaySources] over the app's repositories. The profile reads the navigation, which has its own saved copy. */
class EngineTodaySources(
    private val navigation: NavigationRepository,
    private val attention: AttentionRepository,
    private val workspace: WorkspaceRepository,
) : TodaySources {
    override suspend fun frame(scope: Scope): NavigationLoad = navigation.load(scope)

    override suspend fun attention(scope: Scope): AttentionLoad = attention.load(scope)

    override suspend fun profile(scope: Scope): HomeProfile {
        val root = workspace.navigation(scope)
        val capabilities = root.optJSONArray("supported_capabilities").strings()
        return HomeProfile(
            fullName = root.optJSONObject("user")?.optString("full_name"),
            supportsRequests = REQUESTS_CAPABILITY in capabilities,
        )
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }

    private companion object {
        const val REQUESTS_CAPABILITY = "requests.inbox.v2"
    }
}
