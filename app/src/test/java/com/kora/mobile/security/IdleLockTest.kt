package com.kora.mobile.security

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import org.junit.Assert.assertEquals
import org.junit.Test

class IdleLockTest {
    private var clock = 0L
    private var hasLock = true

    private fun lock() = IdleLock(now = { clock }, canLock = { hasLock })

    private fun minutes(n: Long) = n * 60_000L

    @Test
    fun locksOnlyWhenAwayForTheWholeFiveMinutes() {
        val cases =
            listOf(
                "just under five minutes" to (minutes(5) - 1 to false),
                "exactly five minutes" to (minutes(5) to true),
                "an hour" to (minutes(60) to true),
                "a quick glance away" to (minutes(1) to false),
            )
        for ((name, case) in cases) {
            clock = 0L
            val lock = lock()
            lock.onBackground()
            clock = case.first
            lock.onForeground()
            assertEquals(name, case.second, lock.locked.value)
        }
    }

    @Test
    fun activityStartsTheFiveMinutesAgain() {
        val lock = lock()
        clock = minutes(4)
        lock.onActivity()
        clock = minutes(8)
        lock.onForeground()
        assertEquals("four minutes since the last touch", false, lock.locked.value)
        clock = minutes(9)
        lock.onForeground()
        assertEquals("five minutes since the last touch", true, lock.locked.value)
    }

    @Test
    fun goingToTheBackgroundCountsAsUse() {
        val lock = lock()
        clock = minutes(30)
        lock.onBackground()
        clock = minutes(34)
        lock.onForeground()
        assertEquals(false, lock.locked.value)
    }

    @Test
    fun unlockUncoversAndStartsTheIdleTimeAgain() {
        val lock = lock()
        lock.onBackground()
        clock = minutes(6)
        lock.onForeground()
        assertEquals(true, lock.locked.value)
        lock.unlock()
        assertEquals(false, lock.locked.value)
        clock = minutes(10)
        lock.onForeground()
        assertEquals("four minutes after unlocking", false, lock.locked.value)
    }

    @Test
    fun activityWhileCoveredDoesNotUncover() {
        val lock = lock()
        clock = minutes(6)
        lock.onForeground()
        lock.onActivity()
        assertEquals(true, lock.locked.value)
    }

    @Test
    fun aPhoneWithoutALockIsNeverCovered() {
        hasLock = false
        val lock = lock()
        lock.onBackground()
        clock = minutes(60)
        lock.onForeground()
        assertEquals(false, lock.locked.value)
    }

    @Test
    fun phonesBeforeAndroid11UseTheWeakClassWithThePhoneLock() {
        assertEquals(BIOMETRIC_STRONG or DEVICE_CREDENTIAL, authenticatorsFor(Build.VERSION_CODES.R))
        assertEquals(BIOMETRIC_STRONG or DEVICE_CREDENTIAL, authenticatorsFor(Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
        assertEquals(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, authenticatorsFor(Build.VERSION_CODES.Q))
        assertEquals(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, authenticatorsFor(Build.VERSION_CODES.O))
    }
}
