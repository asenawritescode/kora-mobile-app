package com.kora.mobile.feature.till

import com.kora.mobile.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Test

class FinderStateTest {
    private fun stocked(stock: Int?) = FinderItem("k", "Name", null, Money(1), stock = stock)

    @Test
    fun stockLevelFollowsTheCount() {
        val cases =
            listOf(
                null to StockLevel.Untracked,
                0 to StockLevel.Out,
                -3 to StockLevel.Out,
                1 to StockLevel.Low,
                9 to StockLevel.Low,
                10 to StockLevel.Ok,
                74 to StockLevel.Ok,
            )
        for ((stock, level) in cases) assertEquals("stock $stock", level, stocked(stock).stockLevel)
    }

    @Test
    fun moreIsTheNextStepOfTwentyAtMost() {
        val items = FlourResults
        val cases = listOf(5 to 0, 6 to 1, 25 to 20, 40 to 20, 127 to 20, 2 to 0)
        for ((total, more) in cases) assertEquals("total $total", more, FinderResults(items, total = total).more)
    }

    @Test
    fun addQuantityReadsTheNumberTypedFirst() {
        val cases =
            listOf(
                "" to 1,
                "unga" to 1,
                "3 jogoo 2" to 3,
                "6110000" to 1,
                "12 sugar" to 12,
                "0 sugar" to 1,
            )
        for ((query, quantity) in cases) {
            assertEquals(query, quantity, baseState().copy(query = query).addQuantity)
        }
    }

    @Test
    fun searchingIsFalseForBlankText() {
        assertEquals(false, baseState().copy(query = "  ").searching)
        assertEquals(true, baseState().copy(query = "a").searching)
    }

    @Test
    fun activeIsTheRowAtTheActiveIndexOrNull() {
        assertEquals("jogoo", FinderResults(FlourResults).active?.key)
        assertEquals("pembe", FinderResults(FlourResults, activeIndex = 1).active?.key)
        assertEquals(null, FinderResults(emptyList()).active)
        assertEquals(null, FinderResults(FlourResults, activeIndex = 9).active)
    }

    @Test
    fun matchRangesMarkWholeWordsIgnoringCase() {
        val cases =
            listOf(
                Triple("Jogoo maize flour", listOf("jogoo"), listOf(0..4)),
                Triple("Jogoo maize flour", listOf("FLOUR"), listOf(12..16)),
                Triple("Jogoo maize flour", listOf("jog"), emptyList<IntRange>()),
                Triple("Jogoo maize flour", listOf("jogoo", "maize"), listOf(0..4, 6..10)),
                Triple("Jogoo maize flour", emptyList(), emptyList()),
                Triple("Jogoo maize flour", listOf(" "), emptyList()),
            )
        for ((text, words, ranges) in cases) assertEquals("$text $words", ranges, matchRanges(text, words))
    }

    @Test
    fun titleJoinsNameAndSize() {
        assertEquals("Name", stocked(1).title)
        assertEquals("Jogoo maize flour 2 kg", Favourites[0].title)
    }
}

class FinderFilterTest {
    @Test
    fun everyFilterReadsBackFromItsKey() {
        val filters =
            listOf(
                FinderFilter.All,
                FinderFilter.Favourites,
                FinderFilter.Recent,
                FinderFilter.Category("a:b"),
            )
        for (filter in filters) assertEquals(filter, FinderFilter.fromKey(filter.key))
    }

    @Test
    fun anUnknownOrMissingKeyIsAll() {
        assertEquals(FinderFilter.All, FinderFilter.fromKey(null))
        assertEquals(FinderFilter.All, FinderFilter.fromKey("tabs"))
    }
}
