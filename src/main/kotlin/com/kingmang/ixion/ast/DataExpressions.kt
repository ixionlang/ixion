package com.kingmang.ixion.ast

import com.kingmang.ixion.ExprVisitor
import com.kingmang.ixion.api.Context
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.matching.PatternPlan
import com.kingmang.ixion.runtime.AdtType
import com.kingmang.ixion.runtime.StructType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type

/** The unit value used where an expression produces no other data. */
class UnitExpression(pos: Position) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitUnit]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitUnit(this)
}

/** An ordered product of expressions. */
class TupleExpression(pos: Position, val elements: MutableList<Expression>) : Expression(pos) {
    /** Structural type assigned to the tuple by the checker. */
    val tupleType: TupleType
        get() = resolvedType()

    /** Delegates to [ExprVisitor.visitTuple]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitTuple(this)
}

/** A named reference with explicit generic arguments. */
class TypeApplicationExpression(pos: Position, val name: Token, val types: List<TypeStatement>) : Expression(pos) {
    /** Applied algebraic type used when emitting a specialized variant. */
    val adtType: AdtType
        get() = resolvedType()

    /** Resolved arguments in the same order as the type syntax. */
    var resolvedTypes: List<Type> = emptyList()

    /** Delegates to [ExprVisitor.visitTypeApplication]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitTypeApplication(this)
}

/** Functional structure update that replaces selected fields on a copy of the base value. */
class UpdateExpression(pos: Position, val base: Expression, val fields: List<Pair<Token, Expression>>) : Expression(pos) {
    /** Resolved structure whose field layout determines construction order. */
    val structType: StructType
        get() = resolvedType()

    /** Delegates to [ExprVisitor.visitUpdate]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitUpdate(this)
}

/** Statements followed by an optional result in the same lexical scope. */
class BlockExpression(pos: Position, val block: BlockStatement, val result: Expression?) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitBlockExpression]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitBlockExpression(this)
}

/** Ordered pattern matching over a single evaluation of the subject. */
class CaseExpression(pos: Position, val subject: Expression, val branches: List<CaseBranch>) : Expression(pos) {
    /** Delegates to [ExprVisitor.visitCaseExpression]. */
    override fun <R> accept(visitor: ExprVisitor<R>): R = visitor.visitCaseExpression(this)
}

/** One pattern, its optional guard and the expression evaluated on success. */
class CaseBranch(val pattern: Pattern, val guard: Expression?, val body: BlockExpression) {
    /** Decision and extraction plan installed during type checking. */
    var plan: PatternPlan? = null

    /** Branch scope shared by pattern bindings, the guard and the body. */
    val context: Context get() = body.block.context
}
