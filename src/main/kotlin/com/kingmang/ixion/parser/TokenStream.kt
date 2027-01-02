package com.kingmang.ixion.parser

import com.kingmang.ixion.lexer.Lexer
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType

/** Buffers lexer output for lookahead and rollback of speculative parses. */
internal class TokenStream(private val lexer: Lexer) {
    /** Tokens already read from the lexer but still available to the parser. */
    private val pending = ArrayDeque<Token>()

    /** Tokens consumed during the active speculative parse. */
    private var checkpoint: MutableList<Token>? = null

    /** Looks ahead by [offset] tokens, repeating EOF beyond the end of input. */
    fun peek(offset: Int = 0): Token {
        while (pending.size <= offset) {
            val last = pending.lastOrNull()
            if (last?.type == TokenType.EOF) return last
            pending.addLast(requireNotNull(lexer.tokenize()))
        }
        return pending[offset]
    }

    /** Removes the next token and records it for rollback when a checkpoint is active. */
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
