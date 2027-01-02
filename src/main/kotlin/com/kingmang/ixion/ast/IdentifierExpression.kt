package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Reference to a local or qualified name before binding resolution. */
class IdentifierExpression(
    pos: Position?,
    val identifier: Token
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitIdentifierExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitIdentifierExpr(this)
    }
}