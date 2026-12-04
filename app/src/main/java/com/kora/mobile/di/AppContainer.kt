package com.kora.mobile.di

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.kora.mobile.BuildConfig
import com.kora.mobile.core.config.InstanceStore
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.SecretVault
import com.kora.mobile.data.AttentionRepository
import com.kora.mobile.data.CloudAuthClient
import com.kora.mobile.data.ConnectivityRepository
import com.kora.mobile.data.CurrencyRepository
import com.kora.mobile.data.EngineAskZanaSource
import com.kora.mobile.data.EngineFrameSources
import com.kora.mobile.data.NavigationRepository
import com.kora.mobile.data.NotificationsRepository
import com.kora.mobile.data.PreferencesSessionMemory
import com.kora.mobile.data.PreferencesStore
import com.kora.mobile.data.SaleNumberStore
import com.kora.mobile.data.SavedWorkspaceCopies
import com.kora.mobile.data.SessionRepository
import com.kora.mobile.data.SseRealtimeSource
import com.kora.mobile.data.StoredWorkspaceInstances
import com.kora.mobile.data.TillRepository
import com.kora.mobile.data.WorkspaceRepository
import com.kora.mobile.data.records.EngineRecordRepository
import com.kora.mobile.data.records.EngineUploadRepository
import com.kora.mobile.data.records.KoraHttpTransport
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.data.records.UserDirectory
import com.kora.mobile.data.requests.EngineRequestsRepository
import com.kora.mobile.domain.model.Scope
import com.kora.mobile.feature.till.CurrencySource
import com.kora.mobile.feature.till.RepositoryTillSetup
import com.kora.mobile.feature.till.TillSetupLoader
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The app's dependencies, wired by hand and built once by the application. Screens reach it through
 * [LocalAppContainer] in their `<Name>Route` composable and hand what a ViewModel needs to [factoryOf].
 */
class AppContainer(
    context: Context,
    canSync: (Scope) -> Boolean,
) {
    private val appContext = context.applicationContext
    val instanceStore = InstanceStore(appContext)
    val vault = SecretVault(appContext)
    private val http = KoraHttpClient(vault)
    private val database = KoraDatabase.get(appContext)

    val workspace =
        WorkspaceRepository(http, database, vault, EngineContractDecoder.fromAssets(appContext), canSync)
    val navigation = NavigationRepository(http, database, vault)
    val currency = CurrencyRepository(http, database, vault)
    val attention = AttentionRepository(http, database, vault)
    val records = EngineRecordRepository(http, workspace)
    val userDirectory = UserDirectory(KoraHttpTransport(http))
    val requests =
        EngineRequestsRepository(KoraHttpTransport(http)) { scope, name ->
            (userDirectory.find(scope, name) as? RecordResult.Ok)?.value?.label
        }
    val uploads = EngineUploadRepository(http)
    val askZana = EngineAskZanaSource(http)

    /** Counts the records saved by the forms; an open list reloads when it changes. */
    val recordSaves = MutableStateFlow(0)
    val frameSources = EngineFrameSources(navigation, records)
    val preferences = PreferencesStore.of(appContext)
    val notifications =
        NotificationsRepository(
            database.localDao,
            vault,
            SseRealtimeSource { scope, path, query -> http.openEventStream(scope, path, query) },
        )
    val till =
        TillRepository(
            http,
            EngineContractDecoder.fromAssets(appContext),
            database.localDao,
            vault,
            workspace.localRecords,
        )
    val connectivity = ConnectivityRepository(appContext, database.localDao)
    val saleNumbers = SaleNumberStore(database.localDao, vault)
    val currencySource = CurrencySource(currency::currency)
    private val tillSources =
        RepositoryTillSetup(
            workspace,
            currency,
            SavedWorkspaceCopies(database.localDao, vault, EngineContractDecoder.fromAssets(appContext)),
        )
    internal val tillSetup = TillSetupLoader(tillSources.saved, tillSources)
    val session =
        SessionRepository(
            CloudAuthClient(BuildConfig.CLOUD_BASE_URL),
            http,
            StoredWorkspaceInstances(instanceStore, BuildConfig.DEFAULT_SERVER_URL),
            PreferencesSessionMemory(appContext),
        )
}

/** The container of the running app. Provided by the activity content; a route read without one is a bug. */
val LocalAppContainer =
    staticCompositionLocalOf<AppContainer> { error("AppContainer is not provided") }

/** A ViewModel factory for a ViewModel built from container parts: `viewModel(factory = factoryOf { Vm(a, b) })`. */
@Suppress("UNCHECKED_CAST")
fun <VM : ViewModel> factoryOf(create: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val viewModel = create()
            require(modelClass.isInstance(viewModel)) { "Factory builds ${viewModel::class}, not $modelClass" }
            return viewModel as T
        }
    }
