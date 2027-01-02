package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.ast.PostfixExpression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.parser.Parser

/** Parses unary operators following their operand. */
data class PostfixOperatorParser(override val precedence: Int) : InfixParselet {
    /** Wraps the existing operand without reading a right operand. */
    override fun parse(parser: Parser, left: Expression, token: Token): Expression {
        val pos = parser.pos
        return PostfixExpression(pos, left, token)
    }
}