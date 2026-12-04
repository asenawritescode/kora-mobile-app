package com.kora.mobile.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.kora.mobile.OutboxSyncWorker
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Whether the phone has a working network connection right now. */
interface NetworkStatus {
    /** Emits the current answer first, then every change, until collection stops. */
    val online: Flow<Boolean>
}

/** What is saved on this phone and not yet accepted by the Engine, and how to send it now. */
interface Outbox {
    /** How many saved changes are still on their way to the Engine for [scope]. */
    fun waiting(scope: Scope): Flow<Int>

    /** When everything was last known to be sent, in epoch milliseconds, or null if it never was. */
    fun lastSynced(scope: Scope): Long?

    fun markSynced(
        scope: Scope,
        at: Long,
    )

    /** Runs the outbox sync for [scope] now instead of at the next scheduled time. */
    fun syncNow(scope: Scope)
}

/**
 * [NetworkStatus] from Android's [ConnectivityManager] callbacks (never polling) and [Outbox] over the saved
 * changes in the local database and the [OutboxSyncWorker].
 */
class ConnectivityRepository(
    context: Context,
    private val dao: LocalDao,
) : NetworkStatus,
    Outbox {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(ConnectivityManager::class.java)
    private val memory = appContext.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)

    override val online: Flow<Boolean> =
        callbackFlow {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        trySend(hasInternet(manager.getNetworkCapabilities(network)))
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) {
                        trySend(hasInternet(capabilities))
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }
                }
            trySend(hasInternet(manager.getNetworkCapabilities(manager.activeNetwork)))
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.conflate().distinctUntilChanged()

    override fun waiting(scope: Scope): Flow<Int> =
        dao.observeIntents(scope.key).map { intents -> intents.count { it.status in WAITING_STATUSES } }

    override fun lastSynced(scope: Scope): Long? = memory.getLong(scope.key, NEVER).takeIf { it != NEVER }

    override fun markSynced(
        scope: Scope,
        at: Long,
    ) {
        memory.edit { putLong(scope.key, at) }
    }

    override fun syncNow(scope: Scope) {
        val request =
            OneTimeWorkRequestBuilder<OutboxSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf(SCOPE_KEY to scope.key))
                .build()
        val name = "$WORK_NAME|${scope.key}"
        WorkManager.getInstance(appContext).enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    private fun hasInternet(capabilities: NetworkCapabilities?) =
        capabilities != null &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private companion object {
        const val MEMORY = "kora_connectivity"
        const val WORK_NAME = "outbox-sync"
        const val SCOPE_KEY = "scope_key"
        const val NEVER = -1L

        /** Intent states that still need the Engine's answer; blocked and rejected ones need a person instead. */
        val WAITING_STATUSES = setOf("queued", "sent", "accepted", "outcome_unknown")
    }
}
