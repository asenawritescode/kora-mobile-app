@file:Suppress("MatchingDeclarationName")

package com.kora.mobile.domain.till

import org.json.JSONObject

/**
 * The meaning tokens the till reads, as the Engine publishes them in an operation's or query's
 * `presentation`. Tokens are opaque: they are only ever compared for equality. This is the only file that
 * holds one.
 */
internal object TillMeaning {
    const val CASH_IN = "cash.in"
    const val CASH_OUT = "cash.out"
    const val CASH_MOVE = "cash.move"
    const val REQUEST = "cash.out.request"
    const val CANCEL = "cash.out.request.cancel"
    const val APPROVE = "cash.out.request.approve"
    const val DECLINE = "cash.out.request.decline"
    const val PAYMENTS_BY_METHOD = "payments.by_method"
    const val REFUNDS_BY_METHOD = "refunds.by_method"

    /** Value meanings: the direction of a shared cash operation, and what to do with a held sale at close. */
    const val IN = "in"
    const val OUT = "out"
    const val KEEP = "keep"
    const val VOID = "void"
}

/** The published meaning token of an operation or query's `presentation`, or null when it has none. */
internal fun JSONObject.publishedMeaning(): String? = (opt("meaning") as? String)?.takeIf { it.isNotBlank() }

/** The published `value_meanings` of an operation's `presentation`: input path to (input value to token). */
internal fun JSONObject.publishedValueMeanings(): Map<String, Map<String, String>> {
    val all = optJSONObject("value_meanings") ?: return emptyMap()
    return all.keys().asSequence().associateWith { path ->
        val values = all.optJSONObject(path) ?: JSONObject()
        val tokens = values.keys().asSequence().associateWith { values.opt(it) }
        tokens.mapNotNull { (value, token) -> (token as? String)?.let { value to it } }.toMap()
    }
}

/**
 * The input value of [path] (an input name, or `list.field`) whose published meaning is [token]; null when
 * none carries it or when two values do.
 */
internal fun OperationRef.valueFor(
    path: String,
    token: String,
): String? {
    val values = valueMeanings[path] ?: return null
    return values.keys.filter { values[it] == token }.singleOrNull()
}

/** The items whose published meaning is [token]; the caller decides what none or several mean. */
internal fun <T> byMeaning(
    candidates: List<T>,
    token: String,
    meaningOf: (T) -> String?,
): List<T> = candidates.filter { meaningOf(it) == token }

/** The one top-level input that publishes meanings for a cash direction, or null when none or several do. */
internal fun OperationRef.directionInput(): String? =
    inputs.keys
        .filter { valueFor(it, TillMeaning.IN) != null || valueFor(it, TillMeaning.OUT) != null }
        .singleOrNull()

/** The value of [CashMovement.directionField] that means [direction], or null when the Engine does not publish it. */
internal fun CashMovement.directionValue(direction: Direction): String? {
    val field = directionField ?: return null
    val token = if (direction == Direction.In) TillMeaning.IN else TillMeaning.OUT
    return operation.valueFor(field, token)
}
