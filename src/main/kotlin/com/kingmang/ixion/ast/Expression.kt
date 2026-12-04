package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.parser.Node
import com.kingmang.ixion.runtime.IxType
import com.kingmang.ixion.runtime.UnknownType

abstract class Expression(
    override val position: Position?
) : Node {
    var realType: IxType = UnknownType("unknown")

    /** Reads the type established by a compiler pass for this use of the expression. */
    internal inline fun <reified T : IxType> resolvedType(): T = realType as T

    abstract fun <R> accept(visitor: ExprVisitor<R>): R
}