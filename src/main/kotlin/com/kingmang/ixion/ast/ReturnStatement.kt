package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position

/** Transfers control and a result to the enclosing function's caller. */
class ReturnStatement(
    pos: Position?,
    val expression: Expression?
) : Statement(pos) {

    /** Delegates to [StatementVisitor.visitReturnStmt]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitReturnStmt(this)
    }
}