package com.kora.mobile.feature.till

import com.kora.mobile.domain.Currency
import com.kora.mobile.domain.Money

internal val TestCurrency = Currency(code = "KES", decimals = 0)

private fun item(
    key: String,
    name: String,
    size: String?,
    major: Long,
    detail: String? = null,
    stock: Int? = null,
    inSale: Int = 0,
) = FinderItem(key, name, size, Money(major), detail, stock, inSale)

internal val Favourites =
    listOf(
        item("jogoo", "Jogoo maize flour", "2 kg", 160, inSale = 2),
        item("pembe", "Pembe wheat flour", "2 kg", 220),
        item("kabras", "Kabras sugar", "1 kg", 205, inSale = 1),
        item("mumias", "Mumias sugar", "2 kg", 365, inSale = 3),
        item("fresh", "Fresh Fri cooking oil", "1 L", 405),
        item("brook", "Brookside milk", "500 ml", 75),
        item("festive", "Festive bread", "400 g", 100),
        item("coke", "Coca-Cola", "500 ml", 80),
        item("sunlight", "Sunlight bar soap", "1 kg", 180),
        item("pishori", "Pishori rice", "2 kg", 400),
        item("omo", "Omo washing powder", "1 kg", 410),
        item("colgate", "Colgate toothpaste", "70 g", 155, stock = 0),
    )

internal val Recent =
    listOf(
        item("pembe", "Pembe wheat flour", "2 kg", 220, detail = "Sold 2 min ago"),
        item("fresha", "Fresha milk", "1 L", 130, detail = "Sold 9 min ago"),
        item("rina", "Rina cooking oil", "500 ml × 12 carton", 2460, detail = "Sold 15 min ago"),
        item("brook", "Brookside milk", "500 ml", 75, detail = "Sold 31 min ago"),
    )

internal val Categories =
    listOf(
        FinderCategory("flour", "Flour", 40, "unga"),
        FinderCategory("sugar", "Sugar", 30, "sukari"),
        FinderCategory("oil", "Oil", 42, "mafuta"),
        FinderCategory("rice", "Rice", 12, "mchele"),
        FinderCategory("dairy", "Dairy", 42, "maziwa"),
        FinderCategory("bakery", "Bakery", 8, "mkate"),
    )

internal val DairyItems =
    listOf(
        item("bm500", "Brookside milk", "500 ml", 75, detail = "BM500M", stock = 72),
        item("km500", "KCC milk", "500 ml", 65, detail = "KM500M", stock = 24),
        item("dy500", "Delamere yoghurt", "500 ml", 190, detail = "DY500M", stock = 38),
        item("km250", "KCC milk", "250 ml", 75, detail = "KM250M", stock = 0),
    )

internal val FlourResults =
    listOf(
        item("jogoo", "Jogoo maize flour", "2 kg", 160, detail = "Flour · JMF2KG", stock = 74),
        item("pembe", "Pembe wheat flour", "2 kg", 220, detail = "Flour · PWF2KG", stock = 88),
        item("jwf", "Jogoo wheat flour", "2 kg", 190, detail = "Flour · JWF2KG", stock = 30),
        item("exe", "Exe wheat flour", "2 kg", 185, detail = "Flour · EWF2KG", stock = 4),
        item("jmf", "Jogoo maize flour", "1 kg", 75, detail = "Flour · JMF1KG", stock = 0),
    )

internal fun baseState() =
    FinderState(
        currency = TestCurrency,
        shelf = Favourites + DairyItems,
        favourites = Favourites,
        recent = Recent,
        categories = Categories,
    )
