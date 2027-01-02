package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with arguments packed into an array. */
fun interface IxFunctionN {
    /** Invokes the function with arguments packed into an array. */
    fun apply(arguments: Array<Any?>): Any?
}
