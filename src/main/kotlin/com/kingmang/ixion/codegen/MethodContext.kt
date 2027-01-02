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
    /** Local variable names mapped to ASM slots. */
    val localMap = mutableMapOf<String, Int>()

    /** Physical argument indices, including captured parameters. */
    private val argMap = parameters.mapIndexed { index, parameter -> parameter.first to index }.toMap()

    /** Allocates a local, stores the top stack value and returns the slot index. */
    fun declare(name: String, type: AsmType): Int {
        val slot = ga.newLocal(type)
        localMap[name] = slot
        ga.storeLocal(slot, type)
        return slot
    }

    /** Loads the local binding or falls back to the corresponding method argument. */
    fun load(name: String) {
        val slot = localMap[name]
        if (slot == null) ga.loadArg(argMap.getValue(name)) else ga.loadLocal(slot)
    }

    /** Writes the stack value to the local binding or corresponding argument. */
    fun store(name: String) {
        val slot = localMap[name]
        if (slot == null) ga.storeArg(argMap.getValue(name)) else ga.storeLocal(slot)
    }
}
