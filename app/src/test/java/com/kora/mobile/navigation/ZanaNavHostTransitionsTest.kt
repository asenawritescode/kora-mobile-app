package com.kora.mobile.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.TweenSpec
import com.kora.mobile.design.theme.ZanaMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test

class ZanaNavHostTransitionsTest {
    @Test
    fun pageFadeUsesQuickDuration() {
        val spec = pageFadeSpec() as? TweenSpec<Float>
        assertNotNull(spec)
        assertEquals(ZanaMotion.QUICK_MILLIS, spec!!.durationMillis)
    }

    @Test
    fun animationsOffSwitchesPagesAtOnce() {
        assertSame(EnterTransition.None, pageEnter(animated = false))
        assertSame(ExitTransition.None, pageExit(animated = false))
    }
}
