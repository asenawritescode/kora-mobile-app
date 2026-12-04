package com.kora.mobile.di

import androidx.lifecycle.ViewModel
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class FactoryOfTest {
    private class First : ViewModel()

    private class Second : ViewModel()

    @Test
    fun buildsTheViewModelAskedFor() {
        val made = First()
        assertSame(made, factoryOf { made }.create(First::class.java))
    }

    @Test
    fun refusesAViewModelOfAnotherType() {
        assertThrows(IllegalArgumentException::class.java) { factoryOf { Second() }.create(First::class.java) }
    }
}
