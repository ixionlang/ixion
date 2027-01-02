package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with two arguments. */
fun interface IxFunction2<A, B, R> {
    /** Invokes the function with two arguments. */
    fun apply(a: A?, b: B?): R?
}