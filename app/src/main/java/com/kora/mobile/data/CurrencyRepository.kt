package com.kora.mobile.data

import com.kora.mobile.core.database.KoraDatabase
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.database.LocalEntry
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.currencyFromSettings
import com.kora.mobile.domain.model.Scope
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import org.json.JSONTokener

/**
 * The workspace currency, read from the Engine's site settings like Studio does. The last good answer is kept in the
 * encrypted local store, so the till still knows the currency offline. Null means unknown: show plain numbers.
 */
class CurrencyRepository(
    private val dao: LocalDao,
    private val vault: PayloadCipher,
    private val reader: EngineReader,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    constructor(http: KoraHttpClient, db: KoraDatabase, vault: PayloadCipher) :
        this(db.localDao, vault, { scope, path, query -> http.get(scope, path, query) })

    suspend fun currency(scope: Scope): Currency? = fetchOrSaved(scope)?.let(::currencyOf)

    /** The saved currency alone, without asking the Engine; null when none was saved. */
    suspend fun savedCurrency(scope: Scope): Currency? = savedCopy(scope)?.let(::currencyOf)

    private fun currencyOf(settings: JSONObject): Currency? =
        currencyFromSettings(
            code = settings.optString(CODE_KEY),
            decimals = settings.optIntOrNull(PRECISION_KEY),
        )

    /** Network first; on any failure the saved copy; null when there is neither. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException") // any failure falls back to the saved copy
    private suspend fun fetchOrSaved(scope: Scope): JSONObject? =
        try {
            val settings = reader.get(scope, SETTINGS_PATH, emptyMap()) as? JSONObject ?: return null
            dao.putEntry(LocalEntry(scope.key, SETTINGS_KEY, vault.encrypt(settings.toString()), clock(), CATEGORY))
            settings
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            savedCopy(scope)
        }

    private suspend fun savedCopy(scope: Scope): JSONObject? {
        val saved = dao.getEntry(scope.key, SETTINGS_KEY)?.let { vault.decrypt(it.encryptedPayload) } ?: return null
        return runCatching { JSONTokener(saved).nextValue() as? JSONObject }.getOrNull()
    }

    private fun JSONObject.optIntOrNull(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null

    private companion object {
        const val CATEGORY = "workspace"
        const val SETTINGS_KEY = "frame:site-settings"
        const val SETTINGS_PATH = "/api/v1/system/settings"
        const val CODE_KEY = "currency"
        const val PRECISION_KEY = "currency_precision"
    }
}
