package com.kingmang.ixion.parser.prefix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.parser.Parser

/** Parses anonymous function expressions. */
class LambdaParser : PrefixParselet {
    /** Delegates parameter and body parsing to the enclosing parser. */
    override fun parse(parser: Parser, token: Token): Expression {
        return parser.parseLambda()
    }
}