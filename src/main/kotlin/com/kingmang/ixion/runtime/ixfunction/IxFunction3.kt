package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with three arguments. */
fun interface IxFunction3<A, B, C, R> {
    /** Invokes the function with three arguments. */
    fun apply(a: A?, b: B?, c: C?): R?
}