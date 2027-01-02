package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Operation that updates a binding after yielding its previous value. */
class PostfixExpression(
    pos: Position?,
    val expression: Expression,
    val operator: Token
) : Expression(pos) {
    /** Local variable index associated with the update. */
    var localIndex: Int = -1

    /** Delegates to [ExprVisitor.visitPostfixExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitPostfixExpr(this)
    }
}