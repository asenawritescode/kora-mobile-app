package com.kora.mobile.feature.till

import android.util.Log
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.data.CurrencyRepository
import com.kora.mobile.data.SavedWorkspaceCopies
import com.kora.mobile.data.WorkspaceRepository
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.domain.till.TillContract
import com.kora.mobile.domain.till.TillContractResolver
import com.kora.mobile.domain.till.TillContractResult
import com.kora.mobile.domain.till.code
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.supervisorScope
import org.json.JSONObject
import java.util.Objects

private const val LOG_TAG = "ZanaTill"
private const val STEP_CATALOG = "catalog"
private const val STEP_MANIFEST = "manifest"
private const val STEP_CURRENCY = "currency"

/** What the till route reads before it can draw: the published catalogue, the page contract and the money. */
internal sealed interface TillSetup {
    data object Loading : TillSetup

    /** [detail] says what failed: the first contract problem's code, or the step and status/kind of a failed call. */
    data class Failed(
        val detail: String?,
    ) : TillSetup

    data class Ready(
        val catalog: EngineApplicationCatalog,
        val contract: TillContract,
        val currency: Currency,
    ) : TillSetup {
        /** Changes when the Engine publishes a different till, so screens built from the old one are rebuilt. */
        val identity: Int get() = Objects.hash(catalog.revision, contract, currency)
    }
}

/** The saved copies of what a till needs, read without asking the Engine; null where nothing was saved. */
internal interface SavedTillSetup {
    suspend fun catalog(scope: Scope): EngineApplicationCatalog?

    suspend fun manifest(
        scope: Scope,
        route: String,
    ): JSONObject?

    suspend fun currency(scope: Scope): Currency?
}

/** What the Engine publishes now; each read throws [KoraError] when it fails. */
internal interface LiveTillSetup {
    suspend fun catalog(scope: Scope): EngineApplicationCatalog

    suspend fun manifest(
        scope: Scope,
        route: String,
    ): JSONObject

    suspend fun currency(scope: Scope): Currency
}

/** [SavedTillSetup] and [LiveTillSetup] over the workspace and currency repositories. */
internal class RepositoryTillSetup(
    private val workspace: WorkspaceRepository,
    private val currency: CurrencyRepository,
    private val copies: SavedWorkspaceCopies,
) : SavedTillSetup,
    LiveTillSetup {
    override suspend fun catalog(scope: Scope) = workspace.publishedCatalog(scope)

    override suspend fun manifest(
        scope: Scope,
        route: String,
    ) = workspace.pageManifest(scope, route)

    override suspend fun currency(scope: Scope) = currency.currency(scope) ?: Currency.PLAIN

    val saved: SavedTillSetup =
        object : SavedTillSetup {
            override suspend fun catalog(scope: Scope) = copies.catalog(scope)

            override suspend fun manifest(
                scope: Scope,
                route: String,
            ) = copies.manifest(scope, route)

            override suspend fun currency(scope: Scope) = currency.savedCurrency(scope)
        }
}

/**
 * Opens the till's setup saved-copy first: when this phone has opened the till before, the saved contract is emitted
 * at once and the Engine is asked in the background (the three reads run side by side). A second value follows only
 * when the Engine publishes something different or refuses; an unreachable Engine leaves the saved till as it is.
 * With nothing saved the Engine's answer is the only value.
 */
internal class TillSetupLoader(
    private val saved: SavedTillSetup,
    private val live: LiveTillSetup,
) {
    fun open(
        scope: Scope,
        route: String,
    ): Flow<TillSetup> =
        flow {
            val remembered = remembered(scope, route)
            if (remembered != null) emit(remembered.setup)
            val fetched = fetch(scope, route)
            val change =
                when {
                    remembered == null -> true
                    fetched.unreachable -> false
                    else -> fetched.setup !is TillSetup.Ready || !fetched.setup.sameAs(remembered)
                }
            if (change) emit(fetched.setup)
        }

    private suspend fun remembered(
        scope: Scope,
        route: String,
    ): Remembered? {
        val catalog = saved.catalog(scope)
        val manifest = saved.manifest(scope, manifestRoute(route))
        if (catalog == null || manifest == null) return null
        val resolved = TillContractResolver.resolve(manifest, catalog) as? TillContractResult.Resolved
        val currency = saved.currency(scope)
        return resolved?.let {
            val setup = TillSetup.Ready(catalog, it.contract, currency ?: Currency.PLAIN)
            Remembered(setup, currencyKnown = currency != null)
        }
    }

    /** The saved till; [currencyKnown] is false when no currency was saved and plain numbers stand in for it. */
    internal class Remembered(
        val setup: TillSetup.Ready,
        val currencyKnown: Boolean,
    )

    private class Fetched(
        val setup: TillSetup,
        val unreachable: Boolean = false,
    )

    private suspend fun fetch(
        scope: Scope,
        route: String,
    ): Fetched {
        var step = STEP_CATALOG
        return try {
            val manifestRoute = manifestRoute(route)
            Log.w(LOG_TAG, "manifest route=$manifestRoute (navigation route=$route)")
            supervisorScope {
                val catalog = async { live.catalog(scope) }
                val manifest = async { live.manifest(scope, manifestRoute) }
                val currency = async { live.currency(scope) }
                val published = catalog.await()
                step = STEP_MANIFEST
                resolve(published, manifest.await()) {
                    step = STEP_CURRENCY
                    currency.await()
                }
            }
        } catch (error: KoraError) {
            Log.w(LOG_TAG, "$step failed: ${error.code}")
            Fetched(TillSetup.Failed("$step ${error.status ?: error.code}"), unreachable = error.retryable)
        } catch (error: IllegalArgumentException) {
            Log.w(LOG_TAG, "$step answer not understood: ${error.message}")
            Fetched(TillSetup.Failed("$step invalid"))
        }
    }

    private suspend fun resolve(
        catalog: EngineApplicationCatalog,
        manifest: JSONObject,
        currency: suspend () -> Currency,
    ): Fetched =
        when (val resolved = TillContractResolver.resolve(manifest, catalog)) {
            is TillContractResult.Resolved -> {
                resolved.skipped.forEach { Log.w(LOG_TAG, "hidden: $it") }
                Fetched(TillSetup.Ready(catalog, resolved.contract, currency()))
            }
            is TillContractResult.Unresolved -> {
                resolved.problems.forEach { Log.w(LOG_TAG, "unresolved: $it") }
                Fetched(TillSetup.Failed(resolved.problems.firstOrNull()?.code))
            }
        }

    private fun manifestRoute(route: String) = NavigationModel.manifestRoute(route)
}

/**
 * True when the Engine's till matches the saved one. A currency that was never saved (plain numbers stand in) is not
 * compared: the Engine's currency is saved as it is read, so the next open starts with it, and the till is never
 * rebuilt only for that.
 */
private fun TillSetup.Ready.sameAs(saved: TillSetupLoader.Remembered) =
    catalog.revision == saved.setup.catalog.revision &&
        contract == saved.setup.contract &&
        (!saved.currencyKnown || currency == saved.setup.currency)
