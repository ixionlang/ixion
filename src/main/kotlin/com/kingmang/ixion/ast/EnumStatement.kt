package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.PublicAccess
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token

/** Algebraic type declaration with named alternatives. */
class EnumStatement(
    pos: Position?,
    val name: Token,
    val values: MutableList<Token?>?,
    val generics: List<Token> = emptyList(),
    val variants: List<VariantDeclaration> = values.orEmpty().filterNotNull().map {
        VariantDeclaration(it, emptyList())
    }
) : Statement(pos), PublicAccess {
    /** Delegates to [StatementVisitor.visitEnum]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitEnum(this)
    }

    /** Returns the source name used to export this declaration. */
    override fun identifier(): String {
        return name.source
    }
}

/** A single variant and its ordered payload declarations. */
data class VariantDeclaration(val name: Token, val fields: List<ParameterStatement>)
