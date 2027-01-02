package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Selection of an element using a receiver and an index expression. */
class IndexAccessExpression(
    pos: Position?,
    val left: Expression,
    val right: Expression
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitIndexAccess]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitIndexAccess(this)
    }
}