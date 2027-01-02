package com.kingmang.ixion.runtime.ixfunction

/** JVM interface for Ixion functions with no arguments. */
fun interface IxFunction0<R> {
    /** Invokes the function with no arguments. */
    fun apply(): R?
}