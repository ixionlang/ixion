package com.kingmang.ixion.lexer

/** Supplies tokens and source coordinates to the parser. */
interface Lexer {
    /** Reads the next token from the input stream. */
    fun tokenize(): Token?

    /** Returns the current source coordinates. */
    fun position(): Position
}
