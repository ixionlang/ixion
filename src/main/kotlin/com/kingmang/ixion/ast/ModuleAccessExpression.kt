package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position

/** Reference to an identifier qualified by another module. */
class ModuleAccessExpression(
    pos: Position?,
    val identifier: IdentifierExpression,
    val foreign: Expression
) :
    Expression(pos) {

    /** Delegates to [ExprVisitor.visitModuleAccess]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitModuleAccess(this)
    }
}