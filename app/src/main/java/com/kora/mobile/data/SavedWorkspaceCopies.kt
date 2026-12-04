package com.kora.mobile.data

import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import com.kora.mobile.core.database.LocalDao
import com.kora.mobile.core.security.PayloadCipher
import com.kora.mobile.domain.model.Scope
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Reads, without asking the Engine, the copies [WorkspaceRepository] saved when it last read the published catalogue
 * and a page manifest. Nothing is written here; a user's copy is never read for another scope.
 */
class SavedWorkspaceCopies(
    private val dao: LocalDao,
    private val vault: PayloadCipher,
    private val decoder: EngineContractDecoder,
) {
    /** The saved actor catalogue, or null when none was saved or it no longer decodes for [scope]. */
    suspend fun catalog(scope: Scope): EngineApplicationCatalog? {
        val saved = read(scope, CATALOG_KEY) ?: return null
        val catalog = runCatching { decoder.decodeApplicationCatalog(saved.toString()) }.getOrNull()
        return catalog?.takeIf { it.businessScope == scope.businessScope }
    }

    /** The saved page manifest of [route] (as `WorkspaceRepository.pageManifest` names it), or null. */
    suspend fun manifest(
        scope: Scope,
        route: String,
    ): JSONObject? = read(scope, "page-manifest:$route")

    private suspend fun read(
        scope: Scope,
        key: String,
    ): JSONObject? {
        val text = dao.getEntry(scope.key, key)?.let { vault.decrypt(it.encryptedPayload) } ?: return null
        return runCatching { JSONTokener(text).nextValue() as? JSONObject }.getOrNull()
    }

    private companion object {
        /** The key `WorkspaceRepository.publishedCatalog` saves under. */
        const val CATALOG_KEY = "till:published-catalog"
    }
}
