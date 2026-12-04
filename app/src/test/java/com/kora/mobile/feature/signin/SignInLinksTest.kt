package com.kora.mobile.feature.signin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignInLinksTest {
    @Test
    fun linksWhosePageDoesNotExistAreLeftOut() {
        val links = SignInLinks.of("https://cloud.example/")

        assertEquals("https://cloud.example/reset", links.reset)
        assertEquals("https://kora.mradiafrica.com/contact", links.help)
        assertNull(links.create)
        assertNull(links.privacy)
    }
}
