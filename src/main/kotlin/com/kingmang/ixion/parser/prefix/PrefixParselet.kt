package com.kingmang.ixion.parser.prefix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.parser.Parser

/** Pratt parser extension for tokens that start an expression. */
interface PrefixParselet {
    /** Builds an expression from the consumed opening token and any required input. */
    fun parse(parser: Parser, token: Token): Expression
}
