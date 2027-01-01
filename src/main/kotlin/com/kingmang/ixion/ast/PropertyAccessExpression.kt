package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.runtime.StructType
import com.kingmang.ixion.types.Type

class PropertyAccessExpression(
    pos: Position?,
    val expression: Expression,
    val identifiers: MutableList<IdentifierExpression>
) : Expression(pos) {
    var typeChain: List<Type> = emptyList()

    fun ownerTypeAt(index: Int): StructType = typeChain[index] as StructType

    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitPropertyAccess(this)
    }
}
