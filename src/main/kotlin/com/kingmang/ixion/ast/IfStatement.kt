package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position

/** Conditional execution with an optional alternative branch. */
class IfStatement(
    pos: Position?,
    val condition: Expression,
    val trueBlock: BlockStatement,
    val falseStatement: Statement?
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitIf]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitIf(this)
    }
}