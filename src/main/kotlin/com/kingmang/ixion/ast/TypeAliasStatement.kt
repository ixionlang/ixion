package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.PublicAccess
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Introduces a possibly generic name for another type expression. */
class TypeAliasStatement(
    pos: Position?,
    val identifier: Token,
    val typeStmt: TypeStatement,
    val generics: List<Token> = emptyList()
) : Statement(pos),
    PublicAccess {

    /** Delegates to [StatementVisitor.visitTypeAlias]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitTypeAlias(this)
    }

    /** Returns the source name used to export this declaration. */
    override fun identifier(): String {
        return identifier.source
    }
}