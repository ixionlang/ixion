package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import java.util.*

/** Parsed type syntax before resolution into a semantic type. */
open class TypeStatement(
    pos: Position?,
    val identifier: Token?,
    val next: Optional<TypeStatement>,
    val listType: Boolean,
    val arguments: List<TypeStatement> = emptyList(),
    val form: TypeForm = TypeForm.NAME,
    val components: List<TypeStatement> = emptyList(),
    val result: TypeStatement? = null
) : Statement(pos) {
    /** Delegates to [StatementVisitor.visitTypeAlias]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitTypeAlias(this)
    }

    companion object {
        /** Creates a synthetic void annotation at the supplied location. */
        fun voidInstance(loc: Position): TypeStatement {
            return TypeStatement(
                loc,
                Token(TokenType.TYPEALIAS, loc.line, loc.col, "void"),
                Optional.empty<TypeStatement>(),
                false
            )
        }
    }
}

/** Distinguishes named, list, tuple and function type syntax. */
enum class TypeForm {
    NAME, LIST, TUPLE, FUNCTION
}
