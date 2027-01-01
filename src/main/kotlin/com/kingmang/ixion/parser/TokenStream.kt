package com.kingmang.ixion.parser

import com.kingmang.ixion.lexer.Lexer
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType

internal class TokenStream(private val lexer: Lexer) {
    private val pending = ArrayDeque<Token>()
    private var checkpoint: MutableList<Token>? = null

    fun peek(offset: Int = 0): Token {
        while (pending.size <= offset) {
            val last = pending.lastOrNull()
            if (last?.type == TokenType.EOF) return last
            pending.addLast(requireNotNull(lexer.tokenize()))
        }
        return pending[offset]
    }

    fun take(): Token {
        val token = peek()
        pending.removeFirst()
        checkpoint?.add(token)
        return token
    }

    /** Parenthesized patterns may start either a type or a tuple. */
    fun <T> attempt(parse: () -> T?): T? {
        check(checkpoint == null)
        val consumed = mutableListOf<Token>()
        checkpoint = consumed
        var result: T? = null
        try {
            result = parse()
            return result
        } finally {
            checkpoint = null
            if (result == null) pending.addAll(0, consumed)
        }
    }
}
