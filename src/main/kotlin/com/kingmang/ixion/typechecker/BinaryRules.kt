package com.kingmang.ixion.typechecker

import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.PrimitiveType.*
import com.kingmang.ixion.types.TypeRelations

/** Defines primitive operand compatibility and result types for binary expressions. */
internal object BinaryRules {
    /** Selects the wider of two numeric primitive types. */
    fun promote(left: PrimitiveType, right: PrimitiveType): PrimitiveType {
        require(left.isNumeric && right.isNumeric)
        return if (TypeRelations.canWiden(left, right)) left else right
    }

    /** Returns the operator's result type or null for unsupported operands. */
    fun result(operator: TokenType, left: PrimitiveType, right: PrimitiveType): PrimitiveType? {
        if (left == ANY || right == ANY || left == UNIT || right == UNIT || left == NEVER || right == NEVER) return null

        val numeric = left.isNumeric && right.isNumeric
        return when (operator) {
            TokenType.AND, TokenType.OR, TokenType.XOR ->
                BOOLEAN.takeIf { left == BOOLEAN && right == BOOLEAN }
            TokenType.EQUAL, TokenType.NOTEQUAL -> BOOLEAN.takeIf { numeric || left == right }
            TokenType.GT, TokenType.GE, TokenType.LT, TokenType.LE -> BOOLEAN.takeIf { numeric }
            TokenType.ADD -> when {
                left == STRING || right == STRING -> STRING
                numeric -> promote(left, right)
                else -> null
            }
            TokenType.SUB, TokenType.MUL, TokenType.DIV, TokenType.MOD ->
                if (numeric) promote(left, right) else null
            TokenType.POW -> left.takeIf { numeric }
            else -> null
        }
    }
}
