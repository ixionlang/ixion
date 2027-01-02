package com.kingmang.ixion.parser

/** Binding powers used by the Pratt parser. Higher numbers bind more tightly. */
object Precedence {
    /** Assignment and compound assignment. */
    @JvmStatic
    val ASSIGNMENT: Int = 1

    /** Exclusive OR. */
    @JvmStatic
    val XOR: Int = 2

    /** Logical disjunction. */
    @JvmStatic
    val OR: Int = 3

    /** Logical conjunction. */
    @JvmStatic
    val AND: Int = 4

    /** Equality and ordering comparisons. */
    @JvmStatic
    val COMPARISON: Int = 5

    /** Addition and subtraction. */
    @JvmStatic
    val SUM: Int = 6

    /** Multiplication, division and remainder. */
    @JvmStatic
    val PRODUCT: Int = 7

    /** Exponentiation. */
    @JvmStatic
    val EXPONENT: Int = 8

    /** Unary operators before an operand. */
    @JvmStatic
    val PREFIX: Int = 9

    /** Operators following an operand. */
    @JvmStatic
    val POSTFIX: Int = 10

    /** Tightest binding level for primary expressions. */
    @JvmStatic
    val PRIMARY: Int = 11
}
