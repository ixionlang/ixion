package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Scalar constant represented by its lexical token. */
class LiteralExpression(
    pos: Position?,
    val literal: Token
) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitLiteralExpr]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitLiteralExpr(this)
    }
}