package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Formal parameter with an optional type annotation. */
class ParameterStatement(
    pos: Position?,
    val name: Token,
    val type: TypeStatement?
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitParameterStmt]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitParameterStmt(this)
    }
}