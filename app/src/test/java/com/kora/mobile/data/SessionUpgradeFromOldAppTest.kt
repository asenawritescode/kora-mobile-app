package com.kora.mobile.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.config.InstanceStore
import com.kora.mobile.core.network.KoraHttpClient
import com.kora.mobile.core.security.SessionSecretStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An update installed over the old app keeps its data: its sign-in must never be taken for a Zana session. */
@RunWith(RobolectricTestRunner::class)
class SessionUpgradeFromOldAppTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val session = context.getSharedPreferences("kora_session", Context.MODE_PRIVATE)

    private class NoSecrets : SessionSecretStore {
        override fun put(
            key: String,
            value: String,
        ) = Unit

        override fun get(key: String): String? = null

        override fun remove(key: String) = Unit
    }

    private fun repository() =
        SessionRepository(
            CloudAuthClient("https://cloud.example"),
            KoraHttpClient(NoSecrets()),
            StoredWorkspaceInstances(InstanceStore(context), ENGINE),
            PreferencesSessionMemory(context),
        )

    @Before fun oldAppData() {
        // What the old app left: a dev Engine saved as the instance, the last person, and the active workspace.
        InstanceStore(context).save("http://10.0.2.2:8000", "dev-shop", "Kora server")
        session
            .edit()
            .putString("last_user", "mary@shop.test")
            .putString("last_email", "mary@shop.test")
            .putString("last_full_name", "Mary W")
            .putString("active_scope", "old-scope")
            .commit()
    }

    @Test fun anOldAppSessionIsNotRestoredAndTheOfflineQueueScopeIsKept() {
        val repository = repository()
        repository.restore()
        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(session.getString("last_user", null))
        assertEquals("old-scope", session.getString("active_scope", null))
    }

    @Test fun aSessionFromAnotherInstanceThanTheOneSavedIsNotRestored() {
        PreferencesSessionMemory(context).save(
            RememberedSession(SessionUser("mary@shop.test", "mary@shop.test", "Mary W"), "some-other-instance"),
        )
        val repository = repository()
        repository.restore()
        assertEquals(SessionState.SignedOut, repository.state.value)
    }

    @Test fun aZanaSessionOnItsOwnInstanceIsRestored() {
        val instance = StoredWorkspaceInstances(InstanceStore(context), ENGINE).open("shop-1")
        PreferencesSessionMemory(context).save(
            RememberedSession(SessionUser("mary@shop.test", "mary@shop.test", "Mary W"), instance.id),
        )
        val repository = repository()
        repository.restore()
        assertEquals("shop-1", (repository.state.value as SessionState.SignedIn).scope.siteRef)
    }

    @Test fun clearingTheMemoryKeepsTheActiveWorkspace() {
        val memory = PreferencesSessionMemory(context)
        memory.save(RememberedSession(SessionUser("mary@shop.test", "", ""), "instance"))
        memory.clear()
        assertNull(memory.load())
        assertTrue(session.getString("last_instance", null) == null)
        assertEquals("old-scope", session.getString("active_scope", null))
    }

    private companion object {
        const val ENGINE = "https://api.example"
    }
}
