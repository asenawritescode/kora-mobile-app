package com.kora.mobile.feature.records.form

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.records.Shown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale

/** Add, edit, remove and undo on real child rows, and the card text for two record types of different shape. */
@RunWith(RobolectricTestRunner::class)
class ChildRowOpsTest {
    private val now = ZonedDateTime.of(2026, 12, 4, 9, 0, 0, 0, ZoneOffset.UTC)
    private val child = ChildRowFixtures.type("b/child-schema.json")
    private val rows = ChildRowFixtures.priceRows()
    private val flat = ChildRowFixtures.type("a/schema.json")

    private fun fresh(id: String) = ChildRowOps.newRow(child.fields, now) { id }

    @Test
    fun aNewRowHasALocalNameThatTheSerializerLeavesOut() {
        val row = fresh("one")
        assertEquals("local:one", ChildRowOps.nameOf(row))
        assertTrue(ChildRowOps.isNew(row))
        assertTrue(!ChildRowOps.isNew(rows.single()))
        assertTrue(ChildRowOps.nameOf(fresh("one")) != ChildRowOps.nameOf(fresh("two")))
    }

    @Test
    fun addAppendsAndEditReplacesByName() {
        val added = ChildRowOps.add(rows, fresh("one") + ("price" to 9.5))
        assertEquals(2, added.size)
        assertEquals(rows.single(), added.first())
        val edited = ChildRowOps.edit(added, rows.single() + ("price" to 7.0))
        assertEquals(listOf(7.0, 9.5), edited.map { it["price"] })
        assertEquals(3, ChildRowOps.edit(edited, fresh("two")).size)
    }

    @Test
    fun removeReturnsTheRowAndWhereItWasAndRestorePutsItBack() {
        val three = listOf(fresh("a"), fresh("b"), fresh("c"))
        val (left, removed) = ChildRowOps.remove(three, "local:b")
        assertEquals(listOf("local:a", "local:c"), left.map(ChildRowOps::nameOf))
        assertEquals(1, removed?.index)
        assertEquals(three, ChildRowOps.restore(left, checkNotNull(removed)))
        assertEquals(three, ChildRowOps.restore(three, removed)) // already there: never twice
        val shorter = ChildRowOps.restore(listOf(three[0]), removed)
        assertEquals(listOf("local:a", "local:b"), shorter.map(ChildRowOps::nameOf))
        assertNull(ChildRowOps.remove(three, "local:zzz").second)
        assertEquals(three, ChildRowOps.remove(three, "local:zzz").first)
    }

    @Test
    fun cardTextComesFromTheChildTypeNotFromNames() {
        val cases =
            listOf(
                Triple("child with a table parent", child to rows.single(), "CURR-0001"),
                Triple("flat type", flat to ChildRowFixtures.expenseRow(), "R0-FIXTURE-1"),
            )
        for ((name, pair, title) in cases) {
            val (type, row) = pair
            val summary = ChildRowSummary.of(row, type, Currency.PLAIN, Locale.US)
            assertEquals(name, Shown.Text(title), summary.title)
            assertTrue("$name: at most three values", summary.cells.size in 1..3)
            assertTrue("$name: no empty cell", summary.cells.none { it.shown == Shown.Empty })
        }
        // The child type marks no list columns, so the price still shows as a stand-in.
        val price = ChildRowSummary.of(rows.single(), child, Currency.PLAIN, Locale.US).cells.single()
        assertEquals("Price", price.label)
        assertTrue((price.shown as Shown.Text).text.contains("4.5"))
    }
}
