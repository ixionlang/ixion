package com.kingmang.ixion.codegen

import com.kingmang.ixion.types.Type
import org.objectweb.asm.commons.GeneratorAdapter
import org.objectweb.asm.Type as AsmType

/** Physical arguments include captured values and, for generic lambdas, the type tags. */
internal class MethodContext(
    val ga: GeneratorAdapter,
    parameters: List<Pair<String, Type>>,
    val generics: List<String>,
    val returnType: Type,
    val tagArgument: Int = parameters.size,
    val bridgeVoidToObject: Boolean = false
) {
    val localMap = mutableMapOf<String, Int>()
    private val argMap = parameters.mapIndexed { index, parameter -> parameter.first to index }.toMap()

    fun declare(name: String, type: AsmType): Int {
        val slot = ga.newLocal(type)
        localMap[name] = slot
        ga.storeLocal(slot, type)
        return slot
    }

    fun load(name: String) {
        val slot = localMap[name]
        if (slot == null) ga.loadArg(argMap.getValue(name)) else ga.loadLocal(slot)
    }

    fun store(name: String) {
        val slot = localMap[name]
        if (slot == null) ga.storeArg(argMap.getValue(name)) else ga.storeLocal(slot)
    }
}
