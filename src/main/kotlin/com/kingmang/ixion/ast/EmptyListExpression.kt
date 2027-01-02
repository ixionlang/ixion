package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.Type

/** Empty list whose element type is supplied by a source token. */
class EmptyListExpression(
    pos: Position?,
    val tokenType: Token
) : Expression(pos) {
    /** Resolved element type retained even when the list contains no values. */
    val elementType: Type
        get() = resolvedType<ListType>().element

    /** Delegates to [ExprVisitor.visitEmptyList]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitEmptyList(this)
    }
}
