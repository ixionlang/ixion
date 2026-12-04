package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.runtime.IxType
import com.kingmang.ixion.runtime.ListType

class LiteralListExpression(
    pos: Position?,
    val entries: MutableList<Expression>
) : Expression(pos) {
    val elementType: IxType
        get() = resolvedType<ListType>().contentType

    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitLiteralList(this)
    }
}