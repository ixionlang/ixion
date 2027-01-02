package com.kingmang.ixion.typechecker

import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.types.PrimitiveType

/** Interprets literal token kinds and their values for type checking. */
object Literals {
    /** Maps a literal to its primitive type. */
    fun typeOf(tokenType: TokenType): PrimitiveType {
        return when (tokenType) {
            TokenType.TRUE, TokenType.FALSE -> PrimitiveType.BOOLEAN
            TokenType.STRING -> PrimitiveType.STRING
            TokenType.CHAR -> PrimitiveType.CHAR
            TokenType.INT -> PrimitiveType.INT
            TokenType.FLOAT -> PrimitiveType.FLOAT
            TokenType.DOUBLE -> PrimitiveType.DOUBLE
            else -> throw IllegalStateException("Unexpected value: $tokenType")
        }
    }

    /** Converts a literal's token text to its runtime value. */
    // The lexer has already decoded escapes and removed delimiters.
    fun decode(token: Token): Any = when (typeOf(token.type)) {
        PrimitiveType.CHAR -> token.source.single()
        PrimitiveType.STRING -> token.source
        PrimitiveType.BOOLEAN -> token.type == TokenType.TRUE
        PrimitiveType.INT -> token.source.toInt()
        PrimitiveType.FLOAT -> token.source.toFloat()
        PrimitiveType.DOUBLE -> token.source.toDouble()
        else -> error("Invalid literal $token")
    }
}
