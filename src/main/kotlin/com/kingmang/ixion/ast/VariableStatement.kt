package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.api.PublicAccess
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import java.util.*

/** Binding declaration with an initializer, mutability flag and optional type annotation. */
class VariableStatement(
    pos: Position?,
    val mutable: Boolean,
    val name: Token,
    val expression: Expression,
    val type: Optional<TypeStatement>
) : Statement(pos), PublicAccess {
    /** JVM local slot, initially unassigned. */
    var localIndex: Int = -1

    /** Delegates to [StatementVisitor.visitVariable]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitVariable(this)
    }

    /** Returns the source name used to export this declaration. */
    override fun identifier(): String {
        return name.source
    }
}