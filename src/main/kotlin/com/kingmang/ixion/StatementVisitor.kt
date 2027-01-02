package com.kingmang.ixion

import com.kingmang.ixion.ast.*

/** Defines statement callbacks for passes that produce a result of type [R]. */
interface StatementVisitor<R> {
    /** Handles a statement through its concrete callback. */
    fun visit(statement: Statement): R

    /** Handles a type alias declaration. */
    fun visitTypeAlias(statement: TypeAliasStatement): R

    /** Handles a lexical block. */
    fun visitBlockStmt(statement: BlockStatement): R

    /** Handles an algebraic type declaration. */
    fun visitEnum(statement: EnumStatement): R

    /** Handles a public declaration. */
    fun visitExport(statement: ExportStatement): R

    /** Handles an expression used as a statement. */
    fun visitExpressionStmt(statement: ExpressionStatement): R

    /** Handles an iteration binding and its loop body. */
    fun visitFor(statement: ForStatement): R

    /** Handles a named function definition. */
    fun visitFunctionStmt(statement: DefStatement): R

    /** Handles a conditional and its branches. */
    fun visitIf(statement: IfStatement): R

    /** Handles a module import. */
    fun visitUse(statement: UseStatement): R

    /** Handles a formal parameter. */
    fun visitParameterStmt(statement: ParameterStatement): R

    /** Handles a function return. */
    fun visitReturnStmt(statement: ReturnStatement): R

    /** Handles a structure declaration. */
    fun visitStruct(statement: StructStatement): R

    /** Handles a type annotation. */
    fun visitTypeAlias(statement: TypeStatement): R

    /** Handles a union type annotation. */
    fun visitUnionType(statement: UnionTypeStatement): R

    /** Handles a binding and its initializer. */
    fun visitVariable(statement: VariableStatement): R

    /** Handles a condition-controlled loop. */
    fun visitWhile(statement: WhileStatement): R
}