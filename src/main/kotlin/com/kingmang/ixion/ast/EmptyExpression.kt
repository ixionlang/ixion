package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Placeholder for an omitted expression. */
class EmptyExpression(
    pos: Position?
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitEmpty]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitEmpty(this)
    }
}