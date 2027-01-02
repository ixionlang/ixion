package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Selection of a named variant through its owning enum expression. */
class EnumAccessExpression(
    pos: Position?,
    val enumType: Expression,
    val enumValue: IdentifierExpression
) : Expression(pos) {
    /** Source name of an identifier used as the enum owner. */
    val enumName: String
        get() = (enumType as IdentifierExpression).identifier.source

    /** Delegates to [ExprVisitor.visitEnumAccess]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitEnumAccess(this)
    }
}