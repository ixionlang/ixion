package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.Context
import com.kingmang.ixion.lexer.Position

/** Ordered statements sharing a lexical context. */
class BlockStatement(
    pos: Position?,
    val statements: MutableList<Statement?>,
    val context: Context
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitBlockStmt]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitBlockStmt(this)
    }
}