package com.kingmang.ixion.optimizer

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.runtime.BuiltInType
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
                BuiltInType.INT -> makeLiteral(original, TokenType.INT, (-literal.literal.source.toInt()).toString(), BuiltInType.INT)
                BuiltInType.FLOAT -> makeLiteral(original, TokenType.FLOAT, (-literal.literal.source.toFloat()).toString(), BuiltInType.FLOAT)
                BuiltInType.DOUBLE -> makeLiteral(original, TokenType.DOUBLE, (-literal.literal.source.toDouble()).toString(), BuiltInType.DOUBLE)
                else -> null
            }

            TokenType.NOT -> if (literal.realType == BuiltInType.BOOLEAN) {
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

        if (lType is BuiltInType && rType is BuiltInType && lType.isNumeric && rType.isNumeric) {
            return foldNumeric(original, l.literal, r.literal, op, original.realType)
        }

        if (lType == BuiltInType.STRING && rType == BuiltInType.STRING && op == TokenType.ADD) {
            val value = l.literal.source + r.literal.source
            return makeLiteral(original, TokenType.STRING, value, BuiltInType.STRING)
        }

        if (lType == BuiltInType.BOOLEAN && rType == BuiltInType.BOOLEAN) {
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

    private fun intOperand(token: Token): Int =
        if (token.type == TokenType.CHAR) token.source.single().code else token.source.toInt()

    /** Evaluates numeric literals using the checked result type, leaving division by zero intact. */
    private fun foldNumeric(original: BinaryExpression, left: Token, right: Token, op: TokenType, resultHint: com.kingmang.ixion.runtime.IxType): Expression? {
        if (resultHint == BuiltInType.CHAR) return null

        // JVM integer arithmetic wraps on overflow. Double.toInt() would clamp instead.
        if (resultHint == BuiltInType.INT && op != TokenType.POW) {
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
            return makeLiteral(original, TokenType.INT, value.toString(), BuiltInType.INT)
        }

        val resultType = when (resultHint) {
            BuiltInType.INT -> TokenType.INT
            BuiltInType.FLOAT -> TokenType.FLOAT
            BuiltInType.DOUBLE -> TokenType.DOUBLE
            else -> if (left.type == TokenType.DOUBLE || right.type == TokenType.DOUBLE) {
                TokenType.DOUBLE
            } else if (left.type == TokenType.FLOAT || right.type == TokenType.FLOAT) {
                TokenType.FLOAT
            } else {
                TokenType.INT
            }
        }

        val l = left.source.toDouble()
        val r = right.source.toDouble()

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
    private fun numericLiteral(expression: Expression, type: TokenType, value: Double): Expression {
        return when (type) {
            TokenType.INT -> makeLiteral(expression, TokenType.INT, value.toInt().toString(), BuiltInType.INT)
            TokenType.FLOAT -> makeLiteral(expression, TokenType.FLOAT, value.toFloat().toString(), BuiltInType.FLOAT)
            TokenType.DOUBLE -> makeLiteral(expression, TokenType.DOUBLE, value.toString(), BuiltInType.DOUBLE)
            else -> throw IllegalArgumentException("Unexpected numeric type: $type")
        }
    }

    /** Creates a checked boolean literal at the folded expression's source position. */
    private fun booleanLiteral(expression: Expression, value: Boolean): Expression {
        return if (value) makeLiteral(expression, TokenType.TRUE, "true", BuiltInType.BOOLEAN)
        else makeLiteral(expression, TokenType.FALSE, "false", BuiltInType.BOOLEAN)
    }

    /** Builds a literal with the original source position and the supplied checked type. */
    private fun makeLiteral(expression: Expression, type: TokenType, source: String, foldedType: BuiltInType): Expression {
        val pos = expression.position
        val token = Token(type, pos?.line ?: 0, pos?.col ?: 0, source)
        val literal = LiteralExpression(pos, token)
        literal.realType = foldedType
        return literal
    }
}
