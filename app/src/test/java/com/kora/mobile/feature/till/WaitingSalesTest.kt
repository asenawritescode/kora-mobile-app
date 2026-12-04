package com.kora.mobile.feature.till

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.kora.mobile.data.QueueState
import com.kora.mobile.data.QueueStatus
import com.kora.mobile.data.QueuedWrite
import com.kora.mobile.data.offline.IntentDisplay
import com.kora.mobile.design.components.ZanaSyncState
import com.kora.mobile.design.theme.ZanaTheme
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WaitingSalesTest {
    @get:Rule
    val rule = createComposeRule()

    private val currency = Currency("KES", 0)

    private val sales =
        listOf(
            WaitingSale("S-0431", Money(1240), currency, ZanaSyncState.Waiting),
            WaitingSale("S-0430", Money(460), currency, ZanaSyncState.Waiting),
            WaitingSale("S-0428", Money(980), currency, ZanaSyncState.Sent),
        )

    private fun write(
        key: String,
        status: QueueStatus,
        number: String? = null,
        total: Long = 0,
    ) = QueuedWrite(key, "pos.core~sales~record", status, number?.let { IntentDisplay(it, total, "KES") })

    @Test
    fun eachSaleShowsItsNumberAmountAndMarker() {
        rule.setContent { ZanaTheme(dark = false) { WaitingSales(sales) } }
        for (sale in sales) {
            rule.onNodeWithText(sale.number!!).assertExists()
            rule.onNodeWithText(sale.amount!!.format(currency)).assertExists()
        }
        rule.onAllNodesWithText("Waiting").assertCountEquals(2)
        rule.onAllNodesWithText("Sent").assertCountEquals(1)
    }

    @Test
    fun waitingSentAndFailedRowsShowAndNeverAnOperationRef() {
        val rows = sales + WaitingSale("S-0429", Money(3450), currency, ZanaSyncState.Failed)
        rule.setContent { ZanaTheme(dark = false) { WaitingSales(rows) } }
        rule.onNodeWithText("S-0429").assertExists()
        rule.onAllNodesWithText("Not accepted").assertCountEquals(1)
        rule.onAllNodesWithText("Waiting").assertCountEquals(2)
        rule.onAllNodesWithText("Sent").assertCountEquals(1)
        rule.onAllNodesWithText("pos.core~sales~record", substring = true).assertCountEquals(0)
    }

    @Test
    fun aChangeWithoutDisplayDataIsOneGenericRow() {
        val rows = listOf(WaitingSale(null, null, currency, ZanaSyncState.Waiting))
        rule.setContent { ZanaTheme(dark = false) { WaitingSales(rows) } }
        rule.onNodeWithText("1 change").assertExists()
        rule.onAllNodesWithText("pos.core~sales~record", substring = true).assertCountEquals(0)
    }

    @Test
    fun rowsAreMappedFromTheQueueNewestFirstWithRefusedOnTop() {
        val queue =
            QueueState(
                listOf(
                    write("a", QueueStatus.Done, "S-0428", 980),
                    write("b", QueueStatus.NeedsReview, "S-0429", 3450),
                    write("c", QueueStatus.Waiting, "S-0430", 460),
                    write("d", QueueStatus.Waiting),
                    write("e", QueueStatus.Waiting, "S-0431", 1240),
                    write("f", QueueStatus.Done),
                ),
            )
        val rows = waitingSales(queue, currency)
        assertEquals(
            listOf(
                WaitingSale("S-0429", Money(3450), currency, ZanaSyncState.Failed),
                WaitingSale("S-0431", Money(1240), currency, ZanaSyncState.Waiting),
                WaitingSale(null, null, currency, ZanaSyncState.Waiting),
                WaitingSale("S-0430", Money(460), currency, ZanaSyncState.Waiting),
                WaitingSale("S-0428", Money(980), currency, ZanaSyncState.Sent),
            ),
            rows,
        )
        assertEquals(4, queue.unsent)
    }

    @Test
    fun onlyTheLastFewSentChangesStay() {
        val queue = QueueState((1..6).map { write("k$it", QueueStatus.Done, "S-$it", 10) })
        assertEquals(listOf("S-6", "S-5", "S-4"), waitingSales(queue, currency).map { it.number })
    }
}
