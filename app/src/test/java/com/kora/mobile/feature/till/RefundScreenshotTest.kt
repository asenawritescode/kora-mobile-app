package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import com.kora.mobile.design.components.LocalHiddenCaret
import com.kora.mobile.design.components.LocalStaticSpinner
import com.kora.mobile.design.components.ZanaSnackbarState
import com.kora.mobile.domain.Money
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class RefundScreenshotTest {
    private val reasons = listOf("Damaged", "Wrong item", "Changed their mind", "Other")
    private val none = RefundActions({}, {}, {}, {}, {}, {}, {}, {})

    private fun sale(vararg ticked: String): RefundSale {
        val vm = BoardLines
        return RefundSale(
            number = "S-0427",
            register = "REG-1",
            whenSold = SaleWhen.Today("11:52"),
            method = "Cash",
            customer = "Grace Wanjiku",
            cashier = "Joseph K.",
            lines = vm.lines.map { it.copy(selected = it.id in ticked) },
        )
    }

    private fun state(
        lookup: RefundLookup = RefundLookup.Idle,
        receipt: String = "",
        reason: String? = null,
        problem: RefundProblem? = null,
        connection: TillConnection = TillConnection.Online,
    ) = RefundUiState(
        currency = RefundFixtures.currency,
        reasons = reasons,
        receipt = receipt,
        lookup = lookup,
        reason = reason,
        problem = problem,
        connection = connection,
    )

    @Test fun search() = captureLightAndDark("refund__search") { Screen(state()) }

    @Test fun found() =
        captureLightAndDark("refund__found") {
            Screen(state(RefundLookup.Found(sale("L1")), "S-0427", "Damaged"))
        }

    @Test fun noneTicked() =
        captureLightAndDark("refund__none-ticked") {
            Screen(state(RefundLookup.Found(sale()), "S-0427", problem = RefundProblem.NoLines))
        }

    @Test fun reasonMissing() =
        captureLightAndDark("refund__reason-required") {
            Screen(state(RefundLookup.Found(sale("L1")), "S-0427", problem = RefundProblem.ReasonRequired))
        }

    @Test fun refusedOverTheLimit() =
        captureLightAndDark("refund__refused") {
            val refused = RefundProblem.Refused("Needs owner approval (coming soon)")
            Screen(state(RefundLookup.Found(sale("L1", "L2", "L3")), "S-0427", "Damaged", refused))
        }

    @Test fun notFound() = captureLightAndDark("refund__not-found") { Screen(state(RefundLookup.NotFound, "S-9999")) }

    @Test fun offline() =
        captureLightAndDark("refund__offline") {
            Screen(state(RefundLookup.Unavailable, "S-0427", connection = TillConnection.Offline))
        }

    @Composable
    private fun Screen(state: RefundUiState) {
        val toasts = remember { ZanaSnackbarState() }
        CompositionLocalProvider(LocalHiddenCaret provides true, LocalStaticSpinner provides true) {
            Box(Modifier.fillMaxSize()) { RefundScreen(state, none, toasts) }
        }
    }
}

/** The lines of the board's sale (WS-Till `refund`). */
private object BoardLines {
    val lines =
        listOf(
            RefundLine("L1", "Cooking oil 1 L", java.math.BigDecimal(1), org.json.JSONObject(), Money(330)),
            RefundLine("L2", "Unga 2 kg", java.math.BigDecimal(2), org.json.JSONObject(), Money(460)),
            RefundLine("L3", "Bar soap", java.math.BigDecimal(1), org.json.JSONObject(), Money(120)),
        )
}
