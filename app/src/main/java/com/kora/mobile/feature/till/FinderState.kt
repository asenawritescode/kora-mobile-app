package com.kora.mobile.feature.till

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import com.kora.mobile.domain.till.QuantityQuery

/** One thing the cashier can put in the sale. [detail] is the small line under the name, already worded. */
data class FinderItem(
    val key: String,
    val name: String,
    val size: String?,
    val price: Money,
    val detail: String? = null,
    val stock: Int? = null,
    val inSale: Int = 0,
) {
    /** How full the shelf is; [StockLevel.Untracked] when the Engine sent no count. */
    val stockLevel: StockLevel
        get() =
            when {
                stock == null -> StockLevel.Untracked
                stock <= 0 -> StockLevel.Out
                stock < LOW_STOCK_BELOW -> StockLevel.Low
                else -> StockLevel.Ok
            }

    /** The text a screen reader says for the item: name and size. */
    val title: String get() = listOfNotNull(name, size).joinToString(" ")

    private companion object {
        const val LOW_STOCK_BELOW = 10
    }
}

enum class StockLevel { Untracked, Ok, Low, Out }

/** A group of items. [alias] is the local-language name shown after the count. */
data class FinderCategory(
    val id: String,
    val name: String,
    val count: Int,
    val alias: String? = null,
)

/**
 * Which part of the catalogue the grid shows. [key] is the text kept across process death; [fromKey] reads it back
 * and answers [All] for anything it does not know.
 */
sealed interface FinderFilter {
    val key: String

    data object All : FinderFilter {
        override val key = "all"
    }

    data object Favourites : FinderFilter {
        override val key = "favourites"
    }

    data object Recent : FinderFilter {
        override val key = "recent"
    }

    data class Category(
        val id: String,
    ) : FinderFilter {
        override val key get() = CATEGORY_PREFIX + id
    }

    companion object {
        private const val CATEGORY_PREFIX = "category:"

        fun fromKey(key: String?): FinderFilter =
            when {
                key == Favourites.key -> Favourites
                key == Recent.key -> Recent
                key != null && key.startsWith(CATEGORY_PREFIX) -> Category(key.removePrefix(CATEGORY_PREFIX))
                else -> All
            }
    }
}

/**
 * What a search found. [total] counts every match, [items] is the part loaded so far, [highlight] are the words
 * to mark in names (the caller adds words the Engine matched by meaning) and [activeIndex] is the row the keyboard
 * action adds. When nothing matched, [suggestion] is a likely spelling.
 */
data class FinderResults(
    val items: List<FinderItem>,
    val total: Int = items.size,
    val byCode: Boolean = false,
    val highlight: List<String> = emptyList(),
    val activeIndex: Int = 0,
    val suggestion: String? = null,
) {
    /** Size of the next "Show more" step. */
    val more: Int get() = (total - items.size).coerceIn(0, MORE_STEP)

    val active: FinderItem? get() = items.getOrNull(activeIndex)

    private companion object {
        const val MORE_STEP = 20
    }
}

/**
 * Everything the finder draws. Lists the screen has not loaded yet are empty. [shelf] is the grid: the items
 * of the chosen [filter]. [favourites] and [recent] only decide whether their chips are offered.
 */
data class FinderState(
    val currency: Currency,
    val query: String = "",
    val filter: FinderFilter = FinderFilter.All,
    val shelf: List<FinderItem> = emptyList(),
    val favourites: List<FinderItem> = emptyList(),
    val recent: List<FinderItem> = emptyList(),
    val categories: List<FinderCategory> = emptyList(),
    val results: FinderResults = FinderResults(emptyList()),
    val inStockOnly: Boolean = false,
    val scanAvailable: Boolean = true,
) {
    /** The quantity typed in front of the search, read as Studio reads it. */
    val typed: QuantityQuery get() = QuantityQuery.parse(query)

    /** How many one tap adds: the typed quantity, or one. */
    val addQuantity: Int get() = typed.quantity ?: 1

    val searching: Boolean get() = query.isNotBlank()
}

/** The things the cashier can do in the finder. Each default does nothing, so previews and tests set only theirs. */
data class FinderActions(
    val onQueryChange: (String) -> Unit = {},
    val onFilterChange: (FinderFilter) -> Unit = {},
    val onAdd: (FinderItem, Int) -> Unit = { _, _ -> },
    val onShowMore: () -> Unit = {},
    val onToggleInStock: () -> Unit = {},
    val onUseSuggestion: (String) -> Unit = {},
    val onScan: () -> Unit = {},
)

/** Where the words of [text] that match any of [words] sit, whole words only, ignoring case. */
fun matchRanges(
    text: String,
    words: List<String>,
): List<IntRange> {
    val wanted = words.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    if (wanted.isEmpty()) return emptyList()
    return Regex("""[\p{L}\p{N}]+""")
        .findAll(text)
        .filter { it.value.lowercase() in wanted }
        .map { it.range }
        .toList()
}
