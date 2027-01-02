package com.kingmang.ixion.optimizer

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.Type
import kotlin.math.pow

/** Evaluates supported operations on literal operands without applying variable-based algebra. */
class ConstantFoldingVisitor : AstRewriteVisitor() {
    /** Folds literal operands after the shared traversal has rewritten their children. */
    override fun transformExpression(expression: Expression): Expression = when (expression) {
        is BinaryExpression -> foldBinary(expression, expression.left, expression.right) ?: expression
        is PrefixExpression -> foldPrefix(expression, expression.right) ?: expression
        else -> expression
    }

    /** Evaluates supported unary operations on literals, returning null for other operands. */
    private fun foldPrefix(original: PrefixExpression, right: Expression): Expression? {
        val literal = right as? LiteralExpression ?: return null
        return when (original.operator.type) {
            TokenType.SUB -> when (literal.realType) {
                PrimitiveType.INT -> makeLiteral(original, TokenType.INT, (-literal.literal.source.toInt()).toString(), PrimitiveType.INT)
                PrimitiveType.FLOAT -> makeLiteral(original, TokenType.FLOAT, (-literal.literal.source.toFloat()).toString(), PrimitiveType.FLOAT)
                PrimitiveType.DOUBLE -> makeLiteral(original, TokenType.DOUBLE, (-literal.literal.source.toDouble()).toString(), PrimitiveType.DOUBLE)
                else -> null
            }

            TokenType.NOT -> if (literal.realType == PrimitiveType.BOOLEAN) {
                val value = literal.literal.source.toBooleanStrict()
                booleanLiteral(original, !value)
            } else null

            else -> null
        }
    }

    /** Folds numeric, string, and boolean literal pairs without eliminating variable-dependent work. */
    private fun foldBinary(original: BinaryExpression, left: Expression, right: Expression): Expression? {
        val l = left as? LiteralExpression ?: return null
        val r = right as? LiteralExpression ?: return null

        val lType = l.realType
        val rType = r.realType
        val op = original.operator.type

        if (lType is PrimitiveType && rType is PrimitiveType && lType.isNumeric && rType.isNumeric) {
            return foldNumeric(original, l.literal, r.literal, op, original.realType)
        }

        if (lType == PrimitiveType.STRING && rType == PrimitiveType.STRING && op == TokenType.ADD) {
            val value = l.literal.source + r.literal.source
            return makeLiteral(original, TokenType.STRING, value, PrimitiveType.STRING)
        }

        if (lType == PrimitiveType.BOOLEAN && rType == PrimitiveType.BOOLEAN) {
            val lv = l.literal.source.toBooleanStrict()
            val rv = r.literal.source.toBooleanStrict()
            val result = when (op) {
                TokenType.AND -> lv && rv
                TokenType.OR -> lv || rv
                TokenType.XOR -> lv xor rv
                TokenType.EQUAL -> lv == rv
                TokenType.NOTEQUAL -> lv != rv
                else -> return null
            }
            return booleanLiteral(original, result)
        }

        return null
    }

    /** Reads an integral constant, converting character literals to their numeric code units. */
    private fun intOperand(token: Token): Int =
        if (token.type == TokenType.CHAR) token.source.single().code else token.source.toInt()

    /** Evaluates numeric literals using the checked result type, leaving division by zero intact. */
    private fun foldNumeric(original: BinaryExpression, left: Token, right: Token, op: TokenType, resultHint: Type): Expression? {
        if (resultHint == PrimitiveType.CHAR) return null

        // JVM integer arithmetic wraps on overflow. Double.toInt() would clamp instead.
        if (resultHint == PrimitiveType.INT && op != TokenType.POW) {
            val a = intOperand(left)
            val b = intOperand(right)
            val value = when (op) {
                TokenType.ADD -> a + b
                TokenType.SUB -> a - b
                TokenType.MUL -> a * b
                TokenType.DIV -> if (b == 0) return null else a / b
                TokenType.MOD -> if (b == 0) return null else a % b
                else -> return null
            }
            return makeLiteral(original, TokenType.INT, value.toString(), PrimitiveType.INT)
        }

        val resultType = when (resultHint) {
            PrimitiveType.INT -> TokenType.INT
            PrimitiveType.FLOAT -> TokenType.FLOAT
            PrimitiveType.DOUBLE -> TokenType.DOUBLE
            else -> if (left.type == TokenType.DOUBLE || right.type == TokenType.DOUBLE) {
                TokenType.DOUBLE
            } else if (left.type == TokenType.FLOAT || right.type == TokenType.FLOAT) {
                TokenType.FLOAT
            } else {
                TokenType.INT
            }
        }

        // Math.pow takes two doubles even when its result is stored as a float.
        val useFloatOperands = resultType == TokenType.FLOAT && op != TokenType.POW

        fun operand(token: Token): Double {
            val value = when (token.type) {
                TokenType.CHAR, TokenType.INT -> intOperand(token).toDouble()
                TokenType.FLOAT -> token.source.toFloat().toDouble()
                else -> token.source.toDouble()
            }
            return if (useFloatOperands) value.toFloat().toDouble() else value
        }

        val l = operand(left)
        val r = operand(right)

        return when (op) {
            TokenType.ADD -> numericLiteral(original, resultType, l + r)
            TokenType.SUB -> numericLiteral(original, resultType, l - r)
            TokenType.MUL -> numericLiteral(original, resultType, l * r)
            TokenType.DIV -> if (r == 0.0) null else numericLiteral(original, resultType, l / r)
            TokenType.MOD -> if (r == 0.0) null else numericLiteral(original, resultType, l % r)
            TokenType.POW -> numericLiteral(original, resultType, l.pow(r))
            TokenType.GT -> booleanLiteral(original, l > r)
            TokenType.GE -> booleanLiteral(original, l >= r)
            TokenType.LT -> booleanLiteral(original, l < r)
            TokenType.LE -> booleanLiteral(original, l <= r)
            TokenType.EQUAL -> booleanLiteral(original, l == r)
            TokenType.NOTEQUAL -> booleanLiteral(original, l != r)
            else -> null
        }
    }

    /** Converts a folded number into the required literal kind and preserves its source position. */
    private fun numericLiteral(expression: Expression, type: TokenType, value: Double): Expression? {
        // Java source has no Infinity or NaN literal. Keep the operation in both backends.
        if (!value.isFinite() || (type == TokenType.FLOAT && !value.toFloat().isFinite())) return null
        return when (type) {
            TokenType.INT -> makeLiteral(expression, TokenType.INT, value.toInt().toString(), PrimitiveType.INT)
            TokenType.FLOAT -> makeLiteral(expression, TokenType.FLOAT, value.toFloat().toString(), PrimitiveType.FLOAT)
            TokenType.DOUBLE -> makeLiteral(expression, TokenType.DOUBLE, value.toString(), PrimitiveType.DOUBLE)
            else -> throw IllegalArgumentException("Unexpected numeric type: $type")
        }
    }

    /** Creates a checked boolean literal at the folded expression's source position. */
    private fun booleanLiteral(expression: Expression, value: Boolean): Expression {
        return if (value) makeLiteral(expression, TokenType.TRUE, "true", PrimitiveType.BOOLEAN)
        else makeLiteral(expression, TokenType.FALSE, "false", PrimitiveType.BOOLEAN)
    }

    /** Builds a literal with the original source position and the supplied checked type. */
    private fun makeLiteral(expression: Expression, type: TokenType, source: String, foldedType: PrimitiveType): Expression {
        val pos = expression.position
        val token = Token(type, pos?.line ?: 0, pos?.col ?: 0, source)
        val literal = LiteralExpression(pos, token)
        literal.realType = foldedType
        return literal
    }
}
