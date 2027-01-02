package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with one argument. */
fun interface IxFunction1<A, R> {
    /** Invokes the function with one argument. */
    fun apply(a: A?): R?
}