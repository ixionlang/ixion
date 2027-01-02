package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.Type

/** Pairs a checked function signature with the JVM interface used for invocation. */
data class LambdaType(
    override val parameters: MutableList<Pair<String, Type>>,
    override var returnType: Type,
    val functionalInterface: Class<*>
) : CallableType {
    /** Binary name of the functional interface. */
    override val name get() = functionalInterface.name

    /** Returns the erased apply signature, packing more than four arguments into an array. */
    fun erasedApplyDescriptor(): String {
        if (parameters.size > 4) {
            return "([Ljava/lang/Object;)Ljava/lang/Object;"
        }
        val args = "Ljava/lang/Object;".repeat(parameters.size)
        return "($args)Ljava/lang/Object;"
    }
}
