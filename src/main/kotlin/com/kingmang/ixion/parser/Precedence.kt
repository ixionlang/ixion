package com.kingmang.ixion.parser

object Precedence {
    @JvmStatic
    val ASSIGNMENT: Int = 1
    @JvmStatic
    val XOR: Int = 2
    @JvmStatic
    val OR: Int = 3
    @JvmStatic
    val AND: Int = 4
    @JvmStatic
    val COMPARISON: Int = 5
    @JvmStatic
    val SUM: Int = 6
    @JvmStatic
    val PRODUCT: Int = 7
    @JvmStatic
    val EXPONENT: Int = 8
    @JvmStatic
    val PREFIX: Int = 9
    @JvmStatic
    val POSTFIX: Int = 10
    @JvmStatic
    val PRIMARY: Int = 11
}
