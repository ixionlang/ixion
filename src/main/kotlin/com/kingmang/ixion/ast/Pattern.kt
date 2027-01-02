package com.kingmang.ixion.ast

import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.parser.Node

/** Syntax is separate from expressions: matching never invokes a user constructor. */
sealed class Pattern(final override val position: Position, var end: Position = position) : Node

/** Matches any value without introducing a name. */
class WildcardPattern(pos: Position) : Pattern(pos)

/** Binds the matched value to a branch-local name. */
class BindingPattern(val name: Token) : Pattern(Position(name.line, name.col))

/** Matches a scalar literal by value. */
class LiteralPattern(pos: Position, val value: Expression) : Pattern(pos)

/** Matches one variant and its positional payload patterns. */
class ConstructorPattern(pos: Position, val owner: TypeStatement, val variant: Token, val fields: List<Pattern>) : Pattern(pos)

/** Matches named fields of a structure. */
class StructPattern(pos: Position, val type: TypeStatement, val fields: List<Pair<Token, Pattern>>) : Pattern(pos)

/** Matches an ordered sequence of tuple components. */
class TuplePattern(pos: Position, val elements: List<Pattern>) : Pattern(pos)

/** Matches a list prefix with an optional pattern for the remaining elements. */
class ListPattern(pos: Position, val elements: List<Pattern>, val rest: Pattern?) : Pattern(pos)

/** Narrows a value to the specified type and binds the result. */
class TypePattern(pos: Position, val type: TypeStatement, val binding: Token) : Pattern(pos)

/** Collects binding tokens in traversal order, including bindings inside list tails. */
fun Pattern.bindings(): List<Token> = when (this) {
    is BindingPattern -> listOf(name)
    is TypePattern -> listOf(binding)
    is ConstructorPattern -> fields.flatMap {
        it.bindings()
    }
    is StructPattern -> fields.flatMap {
        it.second.bindings()
    }
    is TuplePattern -> elements.flatMap {
        it.bindings()
    }
    is ListPattern -> elements.flatMap {
        it.bindings()
    } + rest?.bindings().orEmpty()
    else -> emptyList()
}
