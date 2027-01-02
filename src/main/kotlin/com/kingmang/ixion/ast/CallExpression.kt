package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.types.Type

/** Invocation of a callable expression with arguments in source order. */
class CallExpression(
    pos: Position?,
    val item: Expression,
    val arguments: MutableList<Expression>
) : Expression(pos) {
    /** Module qualifier for a call resolved outside the current module. */
    var foreign: Token? = null

    /** Type arguments selected for this invocation by the checker. */
    var specialization: Map<String, Type> = emptyMap()

    /** Delegates to [ExprVisitor.visitCall]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitCall(this)
    }
}
