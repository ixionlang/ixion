package com.kingmang.ixion.lexer

import org.apache.commons.text.StringEscapeUtils

data class Token(val type: TokenType, val line: Int, val col: Int, val source: String) {
    override fun toString(): String {
        val text = StringEscapeUtils.escapeJava(source)
        return "${type.name}{$text}@$line:$col"
    }
}
