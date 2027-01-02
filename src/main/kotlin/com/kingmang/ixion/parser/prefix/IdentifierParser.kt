package com.kingmang.ixion.parser.prefix

import com.kingmang.ixion.ast.EmptyListExpression
import com.kingmang.ixion.ast.Expression
import com.kingmang.ixion.ast.IdentifierExpression
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.parser.Parser

/** Parses names and qualified references. */
class IdentifierParser : PrefixParselet {
    /** Joins qualified name segments and recognizes an empty list following a type name. */
    override fun parse(parser: Parser, token: Token): Expression {
        val pos = parser.pos
        val parts = mutableListOf(token.source)
        while (parser.match(TokenType.MODULE)) {
            parts.add(parser.consume(TokenType.IDENTIFIER, "Expected a name after `::`.").source)
        }
        val name = token.copy(source = parts.joinToString("::"))
        if (parser.check(TokenType.LBRACK) && parser.lookAhead(1).type == TokenType.RBRACK) {
            parser.consume()
            parser.consume()
            return EmptyListExpression(pos, name)
        }
        return IdentifierExpression(pos, name)
    }
}
