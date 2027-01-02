package com.kingmang.ixion.ast

import com.kingmang.ixion.StatementVisitor
import com.kingmang.ixion.ast.Statement.TopLevel
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import java.util.*

/** Imports a module with an optional local identifier. */
class UseStatement(
    pos: Position?,
    val stringLiteral: Token,
    val identifier: Optional<Token>) : Statement(pos), TopLevel {

    /** Delegates to [StatementVisitor.visitUse]. */
    override fun <R> accept(visitor: StatementVisitor<R>): R {
        return visitor.visitUse(this)
    }

    companion object {
        /** Synthetic import for the prelude module. */
        val instance: UseStatement = UseStatement(
            Position(0, 0),
            Token(TokenType.STRING, 0, 0, "prelude"),
            Optional.empty()
        )
    }
}