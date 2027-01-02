package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Placeholder retaining tokens that could not form a valid expression. */
class BadExpression(
    pos: Position?,
    vararg badTokens: Token?
) : Expression(pos) {
    /** Tokens available for reporting the malformed expression. */
    val badTokens: Array<out Token?>? = badTokens

    /** Delegates to [ExprVisitor.visitBad]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitBad(this)
    }
}