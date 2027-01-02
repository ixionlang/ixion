package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position

/** Repeats a block while its condition holds. */
class WhileStatement(
    pos: Position?,
    val condition: Expression,
    val block: BlockStatement
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitWhile]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitWhile(this)
    }
}