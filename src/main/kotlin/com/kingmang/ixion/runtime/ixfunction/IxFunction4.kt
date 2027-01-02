package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with four arguments. */
fun interface IxFunction4<A, B, C, D, R> {
    /** Invokes the function with four arguments. */
    fun apply(a: A?, b: B?, c: C?, d: D?): R?
}