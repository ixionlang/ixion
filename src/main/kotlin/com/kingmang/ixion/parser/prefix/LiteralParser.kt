package com.kingmang.ixion.parser.prefix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.ast.LiteralExpression
import com.kingmang.ixion.ast.LiteralListExpression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser

/** Parses scalar and list literals in expression position. */
object LiteralParser : PrefixParselet {
    /** Builds a literal from the opening token and reads list elements when needed. */
    override fun parse(parser: Parser, token: Token): Expression {
        val pos = parser.pos
        if (token.type != TokenType.LBRACK) return LiteralExpression(pos, token)
        val values = parser.expressionsUntil(TokenType.RBRACK, "Missing ']' at the end of the list.")
        return LiteralListExpression(pos, values)
    }
}
