package com.kora.mobile.feature.till

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.kora.mobile.design.PHONE_QUALIFIERS
import com.kora.mobile.design.captureLightAndDark
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_QUALIFIERS)
class FinderScreenshotTest {
    private fun record(
        step: String,
        state: FinderState,
    ) {
        captureLightAndDark("till-finder__$step") {
            Finder(state = state, actions = FinderActions(), modifier = Modifier.fillMaxSize())
        }
        for (theme in listOf("light", "dark")) {
            assertTrue(File("src/test/screenshots/till-finder__${step}__${theme}__phone.png").exists())
        }
    }

    private fun searching(
        query: String,
        results: FinderResults,
    ) = baseState().copy(query = query, results = results)

    @Test
    fun all() = record("all", baseState())

    @Test
    fun favourites() = record("favourites", baseState().copy(filter = FinderFilter.Favourites, shelf = Favourites))

    @Test
    fun recent() = record("recent", baseState().copy(filter = FinderFilter.Recent, shelf = Recent))

    @Test
    fun categoryChosen() =
        record(
            "category-chosen",
            baseState().copy(filter = FinderFilter.Category(Categories[4].id), shelf = DairyItems),
        )

    @Test
    fun typing() =
        record(
            "typing",
            searching("unga", FinderResults(FlourResults, total = 40, highlight = listOf("flour"))),
        )

    @Test
    fun quantity() =
        record(
            "quantity",
            searching("3 jogoo 2", FinderResults(FlourResults.take(3), highlight = listOf("jogoo"))),
        )

    @Test
    fun code() =
        record(
            "code",
            searching(
                "6110000",
                FinderResults(
                    items = FlourResults.reversed(),
                    total = 127,
                    byCode = true,
                ),
            ),
        )

    @Test
    fun noResults() = record("no-results", searching("ugna", FinderResults(emptyList(), suggestion = "unga")))

    @Test
    fun swahili() =
        record(
            "swahili",
            searching("sukari", FinderResults(FlourResults, total = 30, highlight = listOf("flour"))),
        )
}
