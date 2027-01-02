package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.parser.Precedence

/** Distinguishes indexing from explicit generic arguments after a name. */
class IndexAccessParser : InfixParselet {
    /** Reads an index or completes a type application and optional variant qualifier. */
    override fun parse(parser: Parser, left: Expression, token: Token): Expression {
        if (left is IdentifierExpression && parser.isTypeApplication()) {
            val types = parser.remainingTypeArguments()
            var name = left.identifier
            if (parser.match(TokenType.MODULE)) {
                val variant = parser.consume(TokenType.IDENTIFIER, "Expected variant name.")
                name = Token(TokenType.IDENTIFIER, name.line, name.col, name.source + "::" + variant.source)
            }
            return TypeApplicationExpression(left.position!!, name, types)
        }
        val right = parser.expression()
        parser.consume(TokenType.RBRACK, "Missing ']' after the index.")
        return IndexAccessExpression(left.position, left, right)
    }

    /** Binding power of a bracket suffix. */
    override val precedence: Int
        get() = Precedence.POSTFIX
}
