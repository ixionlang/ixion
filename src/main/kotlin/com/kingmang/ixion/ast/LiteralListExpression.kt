package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.Type

class LiteralListExpression(
    pos: Position?,
    val entries: MutableList<Expression>
) : Expression(pos) {
    val elementType: Type
        get() = resolvedType<ListType>().element

    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitLiteralList(this)
    }
}
