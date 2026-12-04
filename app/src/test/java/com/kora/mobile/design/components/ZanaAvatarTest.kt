package com.kora.mobile.design.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ZanaAvatarTest {
    @Test
    fun initialsTakeTheFirstLetterOfTheFirstTwoWords() {
        val cases =
            mapOf(
                "Mama Njeri" to "MN",
                "peter kariuki" to "PK",
                "Grace Wanjiku Kamau" to "GW",
                "  Halima   Abdi  " to "HA",
                "Asha" to "A",
                "" to "?",
                "   " to "?",
            )
        for ((name, initials) in cases) {
            assertEquals("initials of '$name'", initials, name.initials())
        }
    }

    @Test
    fun sameNameAlwaysGetsTheSameTone() {
        val names = listOf("Mama Njeri", "Peter Kariuki", "Akinyi Otieno", "Grace Wanjiku")
        for (name in names) {
            assertEquals(ZanaAvatarTone.pick(name), ZanaAvatarTone.pick("  ${name.uppercase()} "))
        }
    }

    @Test
    fun aSpreadOfNamesReachesEveryTone() {
        val names = listOf("Asha", "Brian", "Mercy", "Otieno", "Akinyi", "Halima", "Kevin", "Peter", "Grace", "Wanjiku")
        val tones = names.map { ZanaAvatarTone.pick(it) }.toSet()
        assertEquals(ZanaAvatarTone.entries.toSet(), tones)
    }

    @Test
    fun avatarDiametersMatchTheSpec() {
        val cases =
            mapOf(
                ZanaAvatarSize.Small to 24f,
                ZanaAvatarSize.Medium to 32f,
                ZanaAvatarSize.Large to 40f,
                ZanaAvatarSize.XLarge to 56f,
            )
        for ((size, dp) in cases) {
            assertEquals("diameter of $size", dp, size.diameter.value, 0f)
        }
    }
}
