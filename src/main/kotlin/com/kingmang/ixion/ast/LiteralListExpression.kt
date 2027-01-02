package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.Type

/** List literal with elements in evaluation order. */
class LiteralListExpression(
    pos: Position?,
    val entries: MutableList<Expression>
) : Expression(pos) {
    /** Checked element type used for the runtime list tag. */
    val elementType: Type
        get() = resolvedType<ListType>().element

    /** Delegates to [ExprVisitor.visitLiteralList]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitLiteralList(this)
    }
}
