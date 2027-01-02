package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.runtime.LambdaType
import com.kingmang.ixion.types.Type

/** Anonymous function with a block body and an explicit or inferred result type. */
class LambdaExpression(
    pos: Position?,
    val parameters: MutableList<ParameterStatement>,
    val returnType: TypeStatement,
    val body: BlockStatement,
    val inferredReturn: Boolean = false
) : Expression(pos) {
    /** Checked callable signature used by the backend. */
    val lambdaType: LambdaType
        get() = resolvedType()

    /** Outer bindings captured by the closure in argument order. */
    var captures: List<Pair<String, Type>> = emptyList()

    /** Delegates to [ExprVisitor.visitLambda]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R {
        return visitor.visitLambda(this)
    }
}
