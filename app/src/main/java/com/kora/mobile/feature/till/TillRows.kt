package com.kora.mobile.feature.till

import com.kora.mobile.data.textOrNull
import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

/** One catalogue row as the till uses it. [row] is kept to build the sale line from. */
internal data class CatalogItem(
    val key: String,
    val name: String,
    val size: String?,
    val price: Money,
    val barcode: String?,
    val shelf: String?,
    val localName: String?,
    val category: String?,
    val favourite: Double?,
    val row: JSONObject,
)

/** Reads catalogue rows through the finder bindings the page publishes (role to row field). */
internal class ItemRows(
    private val bindings: Map<String, String>,
    private val keyField: String,
    private val currency: Currency,
) {
    private fun JSONObject.bound(role: String): String? = bindings[role]?.let { textOrNull(it) }

    fun item(row: JSONObject): CatalogItem? {
        val key = row.textOrNull(keyField)
        val name = row.bound("title")
        val price = row.bound("price")?.toBigDecimalOrNull()
        if (key == null || name == null || price == null) return null
        val minor = price.movePointRight(currency.decimals).setScale(0, RoundingMode.HALF_UP).toLong()
        return CatalogItem(
            key = key,
            name = name,
            size = row.bound("subtitle"),
            price = Money(minor),
            barcode = row.bound("barcode"),
            shelf = row.bound("shelf_code"),
            localName = row.bound("local_name"),
            category = row.bound("category"),
            favourite = row.bound("favourite")?.toDoubleOrNull(),
            row = row,
        )
    }

    /** Units on hand per item at [location] (every location when null), from the stock rows. */
    fun stock(
        rows: List<JSONObject>,
        location: String?,
    ): Map<String, Int> {
        val itemField = bindings["stock_item"]
        val quantityField = bindings["stock_quantity"]
        val locationField = bindings["stock_location"]
        if (itemField == null || quantityField == null) return emptyMap()
        val here =
            rows.filter { location == null || locationField == null || it.textOrNull(locationField) == location }
        val counted =
            here.mapNotNull { row ->
                val item = row.textOrNull(itemField)
                val quantity = row.textOrNull(quantityField)?.toBigDecimalOrNull()
                if (item == null || quantity == null) null else item to quantity
            }
        return counted
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, quantities) -> quantities.reduce(BigDecimal::add).setScale(0, RoundingMode.FLOOR).toInt() }
    }

    fun categories(
        rows: List<JSONObject>,
        items: List<CatalogItem>,
    ): List<FinderCategory> =
        rows.mapNotNull { row ->
            val id = row.textOrNull("name") ?: return@mapNotNull null
            val label = bindings["category_label_field"]?.let(row::textOrNull) ?: id
            FinderCategory(id, label, items.count { it.category == id })
        }
}

/** The item's finder card. [inSale] is how many are in the open sale. */
internal fun CatalogItem.toFinder(
    stock: Map<String, Int>,
    inSale: Int,
): FinderItem = FinderItem(key, name, size, price, stock = stock[key], inSale = inSale)

/** Whether every word of [query] is in the name, size, local name, shelf code or barcode. */
internal fun CatalogItem.matches(query: String): Boolean {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    val haystack = listOfNotNull(name, size, localName, shelf, barcode).joinToString(" ").lowercase()
    return words.isNotEmpty() && words.all { it in haystack }
}

internal fun CatalogItem.hasCode(query: String): Boolean =
    query.isNotBlank() && (query.equals(barcode, true) || query.equals(shelf, true))
