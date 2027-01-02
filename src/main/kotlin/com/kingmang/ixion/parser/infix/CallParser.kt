package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.CallExpression
import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.parser.Precedence

/** Parses invocation syntax after a callable expression. */
class CallParser : InfixParselet {
    /** Collects arguments up to the closing parenthesis and attaches them to the callee. */
    override fun parse(parser: Parser, left: Expression, token: Token): Expression {
        val pos = parser.pos
        val args = parser.expressionsUntil(TokenType.RPAREN, "Expected ')' after the arguments.")
        return CallExpression(pos, left, args)
    }

    /** Binding power of a call following an expression. */
    override val precedence: Int
        get() = Precedence.PRIMARY
}
