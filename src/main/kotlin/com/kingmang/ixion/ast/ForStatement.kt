package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Binds each element of an iterable to a name in the loop body. */
class ForStatement(
    pos: Position?,
    val name: Token,
    val expression: Expression,
    val block: BlockStatement
) : Statement(pos) {
    /** Local slot for the loop binding, initially unassigned. */
    var localNameIndex: Int = -1

    /** Local slot for iteration state, initially unassigned. */
    var localExprIndex: Int = -1

    /** Delegates to [StatementVisitor.visitFor]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitFor(this)
    }
}