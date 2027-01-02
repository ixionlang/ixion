package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.ast.IdentifierExpression
import com.kingmang.ixion.ast.PropertyAccessExpression
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.parser.Precedence

/** Parses a chain of field selections following a receiver. */
class PropertyAccessParser : InfixParselet {
    /** Collects successive dotted names into a single access node. */
    override fun parse(parser: Parser, left: Expression, token: Token): Expression {
        val fields = mutableListOf<IdentifierExpression>()
        do {
            val name = parser.consume(TokenType.IDENTIFIER, "Expected field name after dot.")
            fields.add(IdentifierExpression(Position(name.line, name.col), name))
        } while (parser.match(TokenType.DOT))

        return PropertyAccessExpression(fields.first().position, left, fields)
    }

    /** Binding power used when extending a receiver with a field. */
    override val precedence: Int
        get() = Precedence.PREFIX
}
