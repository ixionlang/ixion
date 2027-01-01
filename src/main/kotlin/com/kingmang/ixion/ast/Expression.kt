package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.parser.Node
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.UnresolvedType

abstract class Expression(
    override val position: Position?
) : Node {
    var realType: Type = UnresolvedType("unknown")

    /** Reads the type established by a compiler pass for this use of the expression. */
    internal inline fun <reified T : Type> resolvedType(): T = realType as T

    abstract fun <R> accept(visitor: ExprVisitor<R>): R
}
