package com.kora.mobile.feature.today

import com.kora.mobile.data.AttentionItem
import com.kora.mobile.domain.FrameModel
import com.kora.mobile.domain.ModuleSource
import com.kora.mobile.domain.NavigationInput
import com.kora.mobile.domain.NavigationModel
import com.kora.mobile.domain.PageSource
import com.kora.mobile.domain.ScreenSource

/** Two different shops, built through the real navigation model, and the states the page draws. */
object TodayFixtures {
    private fun page(
        name: String,
        label: String,
    ) = PageSource(name, name.lowercase(), label)

    val tillShop: FrameModel =
        NavigationModel.build(
            NavigationInput(
                modules =
                    listOf(
                        ModuleSource("alpha", "Alpha", listOf(page("Thing", "Things"), page("Other", "Others"))),
                        ModuleSource("beta", "Beta", listOf(page("Gadget", "Gadgets"))),
                    ),
                views = listOf(ScreenSource("pos", "Counter", "/counter", "register", "tenant.alpha")),
            ),
        )

    val noTillShop: FrameModel =
        NavigationModel.build(NavigationInput(listOf(ModuleSource("beta", "Beta", listOf(page("Gadget", "Gadgets"))))))

    val tasks =
        listOf(
            AttentionItem("r1", "Approve stock transfer", "Main shop to Westlands branch", "task"),
            AttentionItem("r2", "Review supplier bill", "KES 18,900 due on Friday", "task"),
        )

    fun loaded(
        frame: FrameModel,
        attention: SectionState<AttentionItem>,
        name: String? = "Amina Otieno",
    ) = TodayUiState(
        welcomeName = name,
        attention = attention,
        quickActions = TodaySections.quickActions(frame),
        apps = TodaySections.apps(frame),
    )

    val till = loaded(tillShop, SectionState.Items(tasks))
    val noTill = loaded(noTillShop, SectionState.Hidden, name = null)
    val caughtUp = loaded(tillShop, SectionState.Empty)
    val loading = TodayUiState(welcomeName = "Amina Otieno")
    val attentionFailed = loaded(tillShop, SectionState.Failed)
    val pagesFailed =
        TodayUiState("Amina Otieno", SectionState.Empty, SectionState.Failed, SectionState.Failed)
    val emptyWorkspace =
        TodayUiState(null, SectionState.Hidden, SectionState.Hidden, SectionState.Hidden)

    val noActions = TodayActions({}, {}, {}, {}, {}, {})
}
