package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.parser.Node

/** Base node for declarations and executable statements. */
abstract class Statement protected constructor(override val position: Position?) : Node {
    /** Dispatches this node to [visitor] and returns the result. */
    abstract fun <R> accept(visitor: StatementVisitor<R>): R

    /** Marks statements intended for the module's outermost scope. */
    interface TopLevel
}