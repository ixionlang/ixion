package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Unary operator applied before its operand. */
class PrefixExpression(
    pos: Position?,
    val operator: Token,
    val right: Expression
) : Expression(pos) {

    /** Delegates to [ExprVisitor.visitPrefix]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitPrefix(this)
    }
}