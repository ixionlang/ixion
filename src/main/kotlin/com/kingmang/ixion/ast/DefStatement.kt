package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.PublicAccess
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.runtime.DefType

/** Named function declaration with optional generic parameters and a body. */
class DefStatement(
    pos: Position?,
    val name: Token,
    val parameters: MutableList<ParameterStatement>?,
    val returnType: TypeStatement?,
    val body: BlockStatement?,
    val generics: MutableList<Token>?
) : Statement(pos), PublicAccess {

    /** Resolved signature assigned by declaration collection. */
    var functionType: DefType? = null

    /** Delegates to [StatementVisitor.visitFunctionStmt]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitFunctionStmt(this)
    }

    /** Returns the source name used to export this declaration. */
    override fun identifier(): String {
        return name.source
    }
}
