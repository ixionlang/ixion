package com.kingmang.ixion.parser.prefix

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.*
import com.kingmang.ixion.parser.Parser

/** Handles expressions introduced by an opening parenthesis. */
class GroupingParser : PrefixParselet {
    /** Distinguishes unit, grouping and tuple syntax using the closing parenthesis and commas. */
    override fun parse(parser: Parser, token: Token): Expression {
        val pos = Position(token.line, token.col)
        if (parser.match(TokenType.RPAREN)) {
            return UnitExpression(pos)
        }
        val first = parser.expression()
        if (!parser.match(TokenType.COMMA)) {
            parser.consume(TokenType.RPAREN, "Expected ')'.")
            return GroupingExpression(pos, first)
        }
        val elements = parser.expressionsUntil(TokenType.RPAREN, "Expected ')' after tuple.")
        elements.add(0, first)
        return TupleExpression(pos, elements)
    }
}
