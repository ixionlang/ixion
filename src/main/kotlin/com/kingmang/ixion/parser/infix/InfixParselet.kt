package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.parser.Parser

/** Pratt parser extension for tokens following an existing expression. */
interface InfixParselet {
    /** Extends [left] using the consumed operator token and any following operands. */
    fun parse(parser: Parser, left: Expression, token: Token): Expression

    /** Determines whether this operator binds inside the current expression. */
    val precedence: Int
}
