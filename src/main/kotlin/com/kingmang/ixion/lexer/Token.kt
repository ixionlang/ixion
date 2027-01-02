package com.kingmang.ixion.lexer

import org.apache.commons.text.StringEscapeUtils

/** A token's lexical category, starting coordinates and source value. */
data class Token(val type: TokenType, val line: Int, val col: Int, val source: String) {
    /** Renders the token kind, escaped source text and starting coordinates. */
    override fun toString(): String {
        val text = StringEscapeUtils.escapeJava(source)
        return "${type.name}{$text}@$line:$col"
    }
}
