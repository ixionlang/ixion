package com.kingmang.ixion.parser.infix

import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.ast.IdentifierExpression
import com.kingmang.ixion.ast.PropertyAccessExpression
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.parser.Precedence

class PropertyAccessParser : InfixParselet {
    override fun parse(parser: Parser, left: Expression, token: Token): Expression {
        val fields = mutableListOf<IdentifierExpression>()
        do {
            val name = parser.consume(TokenType.IDENTIFIER, "Expected field name after dot.")
            fields.add(IdentifierExpression(Position(name.line, name.col), name))
        } while (parser.match(TokenType.DOT))

        return PropertyAccessExpression(fields.first().position, left, fields)
    }

    override val precedence: Int
        get() = Precedence.PREFIX
}
