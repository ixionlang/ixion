package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.runtime.StructType
import com.kingmang.ixion.types.Type

/** A receiver followed by an ordered chain of field selections. */
class PropertyAccessExpression(
    pos: Position?,
    val expression: Expression,
    val identifiers: MutableList<IdentifierExpression>
) : Expression(pos) {
    /** Resolved types along the chain, starting with the original receiver. */
    var typeChain: List<Type> = emptyList()

    /** Returns the structure owning the field at the given zero-based step. */
    fun ownerTypeAt(index: Int): StructType = typeChain[index] as StructType

    /** Delegates to [ExprVisitor.visitPropertyAccess]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitPropertyAccess(this)
    }
}
