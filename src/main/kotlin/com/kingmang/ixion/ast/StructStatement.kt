package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.PublicAccess
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Declaration of an ordered collection of named fields with optional type parameters. */
class StructStatement(
    pos: Position?,
    val name: Token,
    val fields: MutableList<ParameterStatement>,
     val generics: MutableList<Token>?
) : Statement(pos), PublicAccess {
    /** Delegates to [StatementVisitor.visitStruct]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitStruct(this)
    }

    /** Returns the source name used to export this declaration. */
    override fun identifier(): String {
        return name.source
    }
}