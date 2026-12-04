package com.kora.mobile.feature.till

import org.json.JSONObject

/** Catalogue rows shaped like the Engine's item and stock queries, for the till view model tests. */
internal object TillSaleRows {
    private fun item(
        key: String,
        name: String,
        size: String,
        price: String,
        barcode: String? = null,
        favourite: Int? = null,
    ) = JSONObject()
        .put("name", key)
        .put("item_name", name)
        .put("uom", size)
        .put("price", price)
        .put("barcode", barcode ?: JSONObject.NULL)
        .put("favourite_position", favourite ?: JSONObject.NULL)

    private fun stock(
        key: String,
        quantity: String,
    ) = JSONObject().put("item", key).put("location", "Main").put("quantity", quantity)

    fun catalogue(decimals: Int = 0): Catalogue {
        fun p(amount: Int) = if (decimals == 0) "$amount" else "$amount.00"
        return Catalogue(
            items =
                listOf(
                    item("unga", "Unga", "2 kg", p(230), "6161", 1),
                    item("oil", "Cooking oil", "1 L", p(330), "6162", 2),
                    item("sugar", "Sugar", "1 kg", p(170), "6163", 3),
                ),
            categories = emptyList(),
            stock =
                listOf(
                    stock("unga", "48"),
                    stock("oil", "22"),
                    stock("sugar", "6"),
                    JSONObject().put("item", "unga").put("location", "Other").put("quantity", "99"),
                ),
            fromCache = false,
        )
    }
}
