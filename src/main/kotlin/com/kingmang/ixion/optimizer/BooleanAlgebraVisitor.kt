package com.kingmang.ixion.optimizer

import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.types.PrimitiveType

/**
 * Bounded algebraic normal form (Zhegalkin polynomial) simplification.
 * Only boolean literals and variable reads are admitted as leaves so rewrites can
 * safely change evaluation order and short-circuit guards.
 */
class BooleanAlgebraVisitor : AstRewriteVisitor() {
    /** Attempts a bounded simplification of the current boolean expression. */
    override fun transformExpression(expression: Expression): Expression {
        if (expression.realType != PrimitiveType.BOOLEAN ||
            expression !is BinaryExpression && expression !is PrefixExpression) {
                return expression
            }
        return Conversion(expression).simplify()
    }

    /** Converts a single candidate to a polynomial over the two-element field. */
    private class Conversion(private val original: Expression) {
        /** Source location inherited by replacement nodes. */
        private val position = original.position

        /** Maps each distinct variable to a bit position in a monomial. */
        private val variables = linkedMapOf<String, IdentifierExpression>()

        /** Number of nodes examined during conversion. */
        private var nodes = 0

        /** Running cost of polynomial operations. */
        private var work = 0

        /** Keeps the original unless the polynomial or its complement yields a smaller expression. */
        fun simplify(): Expression {
            val polynomial = read(original) ?: return original
            // A negated complement can be cheaper: !a vs true ^ a.
            val complement = if (0 in polynomial) polynomial - 0 else polynomial + 0
            val directCost = cost(polynomial)
            val negatedCost = 1 + cost(complement)
            if (minOf(directCost, negatedCost) >= nodes) {
                return original
            }

            if (directCost <= negatedCost) {
                return emit(polynomial)
            }
            return PrefixExpression(position, token(TokenType.NOT), emit(complement))
                .also {
                    it.realType = PrimitiveType.BOOLEAN
                }
        }

        /** Encodes supported expressions as sets of monomial masks and abandons unsupported inputs. */
        // Each set bit represents a variable in a monomial. Mask 0 is true, and an empty set is false.
        private fun read(expression: Expression): Set<Int>? {
            nodes++
            if (nodes > MAX_NODES || expression.realType != PrimitiveType.BOOLEAN) {
                return null
            }
            return when (expression) {
                is LiteralExpression -> when (expression.literal.type) {
                    TokenType.TRUE -> ONE
                    TokenType.FALSE -> emptySet()
                    else -> null
                }
                is IdentifierExpression -> {
                    val name = expression.identifier.source
                    if (name !in variables) {
                        if (variables.size >= MAX_VARIABLES) {
                            return null
                        }
                        variables[name] = expression
                    }
                    setOf(1 shl variables.keys.indexOf(name))
                }
                is PrefixExpression -> {
                    if (expression.operator.type != TokenType.NOT) {
                        return null
                    }
                    val right = read(expression.right) ?: return null
                    add(right, ONE)
                }
                is BinaryExpression -> {
                    val op = expression.operator.type
                    if (op !in OPERATORS) {
                        return null
                    }
                    val left = read(expression.left) ?: return null
                    val right = read(expression.right) ?: return null
                    when (op) {
                        TokenType.AND -> multiply(left, right)
                        TokenType.OR -> {
                            val sum = add(left, right) ?: return null
                            val product = multiply(left, right) ?: return null
                            add(sum, product)
                        }
                        TokenType.EQUAL -> {
                            val xor = add(left, right) ?: return null
                            add(xor, ONE)
                        }
                        else -> add(left, right) // XOR and boolean inequality
                    }
                }
                else -> null
            }
        }

        /** Adds polynomials by cancelling terms present in both sets. */
        private fun add(left: Set<Int>, right: Set<Int>): Set<Int>? {
            val result = left.toMutableSet()
            for (term in right) {
                if (!toggleTerm(result, term)) {
                    return null
                }
            }
            return result
        }

        /** Multiplies terms by combining variable masks and cancelling duplicate products. */
        private fun multiply(left: Set<Int>, right: Set<Int>): Set<Int>? {
            val result = mutableSetOf<Int>()
            for (a in left) {
                for (b in right) {
                    if (!toggleTerm(result, a or b)) {
                        return null
                    } // x*x = x
                }
            }
            return result
        }

        /** Adds or cancels one term and checks the expansion budget. */
        // Adding a monomial modulo 2 cancels it if it is already present.
        private fun toggleTerm(terms: MutableSet<Int>, term: Int): Boolean {
            if (++work > MAX_WORK) {
                return false
            }
            if (!terms.add(term)) {
                terms.remove(term)
            }
            return terms.size <= MAX_TERMS
        }

        /** Combines monomials with exclusive OR to reconstruct an expression. */
        private fun emit(polynomial: Set<Int>): Expression {
            if (polynomial.isEmpty()) {
                return literal(TokenType.FALSE)
            }

            val leaves = variables.values.toList()
            return polynomial.sorted().map { mask ->
                emitMonomial(mask, leaves)
            }
                .reduce { left, right ->
                    binary(left, TokenType.XOR, right)
                }
        }

        /** Builds the conjunction of variables selected by [mask]. */
        private fun emitMonomial(mask: Int, leaves: List<IdentifierExpression>): Expression {
            if (mask == 0) {
                return literal(TokenType.TRUE)
            }

            val factors: List<Expression> = leaves.filterIndexed { index, _ ->
                mask and (1 shl index) != 0
            }
            return factors.reduce { left, right ->
                binary(left, TokenType.AND, right)
            }
        }

        /** Creates an operator token at the original source position. */
        private fun token(type: TokenType) =
            Token(type, position?.line ?: 0, position?.col ?: 0, requireNotNull(type.representation))

        /** Creates a boolean literal for a constant polynomial. */
        private fun literal(type: TokenType): Expression =
            LiteralExpression(position, token(type)).also {
                it.realType = PrimitiveType.BOOLEAN
            }

        /** Builds a binary node for the reconstructed expression. */
        private fun binary(left: Expression, op: TokenType, right: Expression): Expression =
            BinaryExpression(position, left, token(op), right).also {
                it.realType = PrimitiveType.BOOLEAN
            }
    }

    companion object {
        /** Maximum number of distinct variables in a candidate. */
        private const val MAX_VARIABLES = 8

        /** Maximum input size considered for a single conversion. */
        private const val MAX_NODES = 256

        /** Upper bound on the number of intermediate monomials. */
        private const val MAX_TERMS = 128

        /** Upper bound on work spent expanding a candidate. */
        private const val MAX_WORK = 4096

        /** Constant polynomial whose only term is the empty product. */
        private val ONE = setOf(0)

        /** Boolean operators supported by the polynomial conversion. */
        private val OPERATORS = setOf(
            TokenType.AND, TokenType.OR, TokenType.XOR, TokenType.EQUAL, TokenType.NOTEQUAL
        )

        /** Estimates the expression size needed to render a polynomial. */
        // A degree-k monomial has k leaves and k-1 ANDs. Joining n terms takes n-1 XORs.
        private fun cost(polynomial: Set<Int>): Int {
            if (polynomial.isEmpty()) {
                return 1
            }
            return polynomial.size - 1 + polynomial.sumOf { mask ->
                if (mask == 0) {
                    1
                } else {
                    2 * mask.countOneBits() - 1
                }
            }
        }
    }
}
