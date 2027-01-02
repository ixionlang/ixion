package com.kingmang.ixion

import com.kingmang.ixion.ast.*

/** Defines expression callbacks for a compiler pass. Each callback returns the pass-specific result [R]. */
interface ExprVisitor<R> {
    /** Handles the unit value. */
    fun visitUnit(expression: UnitExpression): R

    /** Handles an ordered tuple. */
    fun visitTuple(expression: TupleExpression): R

    /** Handles an explicitly specialized name. */
    fun visitTypeApplication(expression: TypeApplicationExpression): R

    /** Handles a functional field update. */
    fun visitUpdate(expression: UpdateExpression): R

    /** Handles a block with an optional result. */
    fun visitBlockExpression(expression: BlockExpression): R

    /** Handles a pattern match with ordered branches. */
    fun visitCaseExpression(expression: CaseExpression): R

    /** Handles an assignment target and its value. */
    fun visitAssignExpr(expression: AssignExpression): R

    /** Handles a malformed expression. */
    fun visitBad(expression: BadExpression): R

    /** Handles a binary operator and its operands. */
    fun visitBinaryExpr(expression: BinaryExpression): R

    /** Handles a call and its arguments. */
    fun visitCall(expression: CallExpression): R

    /** Handles an omitted expression. */
    fun visitEmpty(expression: EmptyExpression): R

    /** Handles an explicitly typed empty list. */
    fun visitEmptyList(expression: EmptyListExpression): R

    /** Handles a parenthesized expression. */
    fun visitGroupingExpr(expression: GroupingExpression): R

    /** Handles a reference to a name. */
    fun visitIdentifierExpr(expression: IdentifierExpression): R

    /** Handles an indexed receiver. */
    fun visitIndexAccess(expression: IndexAccessExpression): R

    /** Handles a scalar literal. */
    fun visitLiteralExpr(expression: LiteralExpression): R

    /** Handles a list of element expressions. */
    fun visitLiteralList(expression: LiteralListExpression): R

    /** Handles a module-qualified reference. */
    fun visitModuleAccess(expression: ModuleAccessExpression): R

    /** Handles a postfix update. */
    fun visitPostfixExpr(expression: PostfixExpression): R

    /** Handles a unary prefix operation. */
    fun visitPrefix(expression: PrefixExpression): R

    /** Handles a chain of field selections. */
    fun visitPropertyAccess(expression: PropertyAccessExpression): R

    /** Handles an anonymous function. */
    fun visitLambda(expression: LambdaExpression): R

    /** Handles a qualified variant reference. */
    fun visitEnumAccess(expression: EnumAccessExpression): R
}