package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position

/** Marks the enclosed declaration as public to importing modules. */
// export statement = pub (public)
class ExportStatement(
    pos: Position?,
    val stmt: Statement,
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitExport]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitExport(this)
    }
}