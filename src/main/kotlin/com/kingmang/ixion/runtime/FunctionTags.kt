package com.kingmang.ixion.runtime

import java.util.Collections
import java.util.WeakHashMap

/** Reified function signatures without keeping otherwise unreachable closures alive. */
object FunctionTags {
    /** Weak keys allow function metadata to disappear when a closure becomes unreachable. */
    private val signatures = Collections.synchronizedMap(WeakHashMap<Any, String>())

    /** Associates a runtime signature with a function and returns the same function. */
    @JvmStatic fun register(function: Any, signature: String): Any {
        signatures[function] = signature
        return function
    }

    /** Returns the registered signature or null for an unregistered function. */
    fun signature(function: Any): String? = signatures[function]
}
