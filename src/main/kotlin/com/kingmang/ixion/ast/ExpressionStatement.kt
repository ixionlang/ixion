package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position

/** Evaluates an expression in statement position and discards its result. */
class ExpressionStatement(
    pos: Position?,
    val expression: Expression
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitExpressionStmt]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitExpressionStmt(this)
    }
}