package com.kora.mobile.feature.till

import androidx.lifecycle.SavedStateHandle
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.till.SaleInputs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The finder's filter chips: All by default, one chip per group, search inside the chip, kept across restarts. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TillFinderFilterTest {
    private val contract = TillFixtures.contract()
    private val session =
        JSONObject(mapOf("name" to "TS-1", "register" to "REG-1", "location" to "Main", "shift" to "SH-1"))

    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private fun item(
        key: String,
        category: String,
        favourite: Int? = null,
    ) = JSONObject()
        .put("name", key)
        .put("item_name", "Product $key")
        .put("uom", "1 kg")
        .put("price", "100")
        .put("category", category)
        .put("favourite_position", favourite ?: JSONObject.NULL)

    private fun group(id: String) = JSONObject().put("name", id).put("category_name", "Group $id")

    private fun shop(favourites: Boolean = true) =
        Catalogue(
            items =
                listOf(
                    item("a1", "g1", favourite = if (favourites) 2 else null),
                    item("a2", "g1"),
                    item("b1", "g2", favourite = if (favourites) 1 else null),
                    item("c1", "g3"),
                ),
            categories = listOf(group("g1"), group("g2"), group("g3")),
            stock = emptyList(),
            fromCache = false,
        )

    private fun till(
        catalogue: Catalogue = shop(),
        saved: SavedStateHandle = SavedStateHandle(),
    ): TillViewModel {
        val inputs = SaleInputs(TillFixtures.catalog(), contract.operations.recordSale, contract.saleContext)
        val parts =
            TillParts(
                currency = Currency("KES", 0),
                session = session,
                inputs = inputs,
                recordSale = contract.operations.recordSale,
                holdSale = contract.operations.holdSale,
                bindings = contract.finderBindings,
                locationField = contract.saleContext["location"],
            )
        return TillViewModel(FakeDesk(catalogue), FakeNumbers(), parts, TillFixtures.clock, saved = saved)
    }

    private val TillViewModel.finder get() = state.value.finder

    private val TillViewModel.shelfKeys get() = finder.shelf.map { it.key }

    private val TillViewModel.resultKeys get() = finder.results.items.map { it.key }

    @Test
    fun allProductsShowByDefault() {
        val vm = till()
        assertEquals(FinderFilter.All, vm.finder.filter)
        assertEquals(listOf("a1", "a2", "b1", "c1"), vm.shelfKeys)
        assertEquals(listOf("Group g1", "Group g2", "Group g3"), vm.finder.categories.map { it.name })
    }

    @Test
    fun aCategoryChipFiltersTheGridAndAllShowsEverythingAgain() {
        val vm = till()
        vm.onFilterChange(FinderFilter.Category("g1"))
        assertEquals(listOf("a1", "a2"), vm.shelfKeys)
        vm.onFilterChange(FinderFilter.Favourites)
        assertEquals(listOf("b1", "a1"), vm.shelfKeys)
        vm.onFilterChange(FinderFilter.All)
        assertEquals(4, vm.shelfKeys.size)
    }

    @Test
    fun searchLooksInTheChosenChipAndInAllOtherwise() {
        val vm = till()
        vm.onQueryChange("product")
        assertEquals(listOf("a1", "a2", "b1", "c1"), vm.resultKeys)
        vm.onFilterChange(FinderFilter.Category("g2"))
        assertEquals(listOf("b1"), vm.resultKeys)
        vm.onQueryChange("product c1")
        assertTrue(vm.resultKeys.isEmpty())
        vm.onFilterChange(FinderFilter.All)
        assertEquals(listOf("c1"), vm.resultKeys)
    }

    @Test
    fun favouritesAreOfferedOnlyWhenTheShopHasThem() {
        assertEquals(listOf("b1", "a1"), till().finder.favourites.map { it.key })
        val plain = till(shop(favourites = false))
        assertTrue(plain.finder.favourites.isEmpty())
        plain.onFilterChange(FinderFilter.Favourites)
        assertEquals(FinderFilter.All, plain.finder.filter)
        assertEquals(4, plain.shelfKeys.size)
    }

    @Test
    fun recentIsOfferedOnlyOnceSomethingWasSold() {
        val vm = till()
        assertTrue(vm.finder.recent.isEmpty())
        vm.onAdd(vm.finder.shelf.first { it.key == "c1" })
        vm.onAdd(vm.finder.shelf.first { it.key == "a2" })
        vm.onFilterChange(FinderFilter.Recent)
        assertEquals(listOf("a2", "c1"), vm.shelfKeys)
    }

    @Test
    fun theChosenChipComesBackAfterTheProcessDies() {
        val saved = SavedStateHandle()
        till(saved = saved).onFilterChange(FinderFilter.Category("g3"))
        val restored = till(saved = SavedStateHandle(mapOf("finder-filter" to saved.get<String>("finder-filter"))))
        assertEquals(FinderFilter.Category("g3"), restored.finder.filter)
        assertEquals(listOf("c1"), restored.shelfKeys)
    }

    @Test
    fun aRestoredChipThatNoLongerExistsFallsBackToAll() {
        val restored = till(saved = SavedStateHandle(mapOf("finder-filter" to "category:gone")))
        assertEquals(FinderFilter.All, restored.finder.filter)
        assertEquals(4, restored.shelfKeys.size)
    }
}
