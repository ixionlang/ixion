package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Two operands joined by an operator token, with precedence encoded by the tree. */
class BinaryExpression(
    pos: Position?,
    val left: Expression,
    val operator: Token,
    val right: Expression
) :
    Expression(pos) {
    /** Delegates to [ExprVisitor.visitBinaryExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitBinaryExpr(this)
    }
}