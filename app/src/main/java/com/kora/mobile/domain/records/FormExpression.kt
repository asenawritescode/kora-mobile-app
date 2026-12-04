package com.kora.mobile.domain.records

/**
 * The small expression language of `depends_on`, `mandatory_depends_on` and constraint conditions: comma-separated
 * tokens that must all hold; each is `field`, `!field`, or `field <op> literal`, optionally prefixed `eval:` and
 * `doc.`. Anything else is unreadable and gives `null`, so the caller can fall back to "visible, not required".
 */
internal object FormExpression {
    /** Marks a field that has no entry in the values at all (JavaScript `undefined`). */
    private object Missing

    private val comparison = Regex("""^(?:doc\.)?([A-Za-z_]\w*)\s*(==|!=|>=|<=|>|<)\s*(\S.*)$""")
    private val identifier = Regex("""^(?:doc\.)?([A-Za-z_]\w*)$""")
    private val literal = Regex("""^(?:'[^']*'|"[^"]*"|[\w.\-]+)$""")

    /** All tokens of [expression] hold; `null` when it is blank or any token cannot be read. */
    fun evaluate(
        expression: String?,
        values: Map<String, Any?>,
    ): Boolean? {
        val tokens =
            expression
                .orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        val results = tokens.map { evaluateToken(it, values) }
        return if (results.any { it == null }) null else results.all { it == true }
    }

    fun evaluateToken(
        token: String,
        values: Map<String, Any?>,
    ): Boolean? {
        val expr = token.trim().removePrefix("eval:").trim()
        val negated = expr.startsWith("!")
        val plain = if (negated) expr.drop(1).trim() else expr
        val compared = comparison.matchEntire(plain)
        return when {
            compared != null && !negated -> compare(compared, values)
            else -> identifier.matchEntire(plain)?.let { truthy(valueOf(it.groupValues[1], values)) != negated }
        }
    }

    private fun compare(
        match: MatchResult,
        values: Map<String, Any?>,
    ): Boolean? {
        val (name, operator, raw) = match.destructured
        if (!literal.matches(raw.trim())) return null
        val left = valueOf(name, values)
        val right = parseLiteral(raw.trim())
        return when (operator) {
            "==" -> looseEquals(left, right)
            "!=" -> !looseEquals(left, right)
            ">" -> toNumber(left) > toNumber(right)
            "<" -> toNumber(left) < toNumber(right)
            ">=" -> toNumber(left) >= toNumber(right)
            else -> toNumber(left) <= toNumber(right)
        }
    }

    private fun valueOf(
        name: String,
        values: Map<String, Any?>,
    ): Any? = values.getOrElse(name) { Missing }

    private fun parseLiteral(raw: String): Any? {
        val text = raw.removeSurrounding("'").removeSurrounding("\"")
        return when (text) {
            "true" -> true
            "false" -> false
            "null" -> null
            else -> text.toDoubleOrNull() ?: text
        }
    }

    private fun truthy(value: Any?): Boolean =
        when (value) {
            null, Missing -> false
            is Boolean -> value
            is Number -> value.toDouble().let { it != 0.0 && !it.isNaN() }
            is String -> value.isNotEmpty()
            is Collection<*> -> value.isNotEmpty()
            else -> true
        }

    private fun looseEquals(
        left: Any?,
        right: Any?,
    ): Boolean {
        val leftNone = left == null || left == Missing
        val rightNone = right == null || right == Missing
        return when {
            leftNone || rightNone -> leftNone && rightNone
            left is String && right is String -> left == right
            isNumeric(left) || isNumeric(right) -> toNumber(left) == toNumber(right)
            else -> left == right
        }
    }

    private fun isNumeric(value: Any?) = value is Number || value is Boolean

    /** JavaScript `Number(value)`: blank text is 0, unreadable text and a missing field are NaN. */
    fun toNumber(value: Any?): Double =
        when (value) {
            null -> 0.0
            is Number -> value.toDouble()
            is Boolean -> if (value) 1.0 else 0.0
            is String -> if (value.isBlank()) 0.0 else value.trim().toDoubleOrNull() ?: Double.NaN
            else -> Double.NaN
        }
}
