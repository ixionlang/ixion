package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.Type

data class LambdaType(
    override val parameters: MutableList<Pair<String, Type>>,
    override var returnType: Type,
    val functionalInterface: Class<*>
) : CallableType {
    override val name get() = functionalInterface.name

    fun erasedApplyDescriptor(): String {
        if (parameters.size > 4) {
            return "([Ljava/lang/Object;)Ljava/lang/Object;"
        }
        val args = "Ljava/lang/Object;".repeat(parameters.size)
        return "($args)Ljava/lang/Object;"
    }
}
