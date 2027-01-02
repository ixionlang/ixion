package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Parenthesized expression preserving the grouping chosen in source. */
class GroupingExpression(
    pos: Position?,
    val expression: Expression
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitGroupingExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitGroupingExpr(this)
    }
}