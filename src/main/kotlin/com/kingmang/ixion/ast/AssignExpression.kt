package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Assignment with separate target and value expressions. */
class AssignExpression(
    pos: Position?,
    val left: Expression,
    val right: Expression
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitAssignExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitAssignExpr(this)
    }
}