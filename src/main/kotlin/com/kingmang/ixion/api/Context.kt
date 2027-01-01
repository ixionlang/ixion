package com.kingmang.ixion.api

import com.kingmang.ixion.api.IxionConstant.Mutability
import com.kingmang.ixion.exception.RedeclarationException
import com.kingmang.ixion.parser.Node
import com.kingmang.ixion.runtime.DefType
import com.kingmang.ixion.types.Type
import java.io.File

class Context {
    private data class Binding(var type: Type?, var mutability: Mutability)

    private val variables = linkedMapOf<String, Binding>()
    private val functions = linkedMapOf<String, MutableList<DefType>>()
    private val types = linkedMapOf<String, Type>()
    var parent: Context? = null

    fun addVariable(name: String, type: Type?) {
        variables[name] = Binding(type, Mutability.IMMUTABLE)
    }

    fun addFunction(name: String, type: DefType) {
        functions.getOrPut(name) {
            arrayListOf()
        }.add(type)
    }

    fun getFunctions(name: String): List<DefType> =
        functions[name] ?: parent?.getFunctions(name).orEmpty()

    fun getFunction(name: String): DefType? =
        getFunctions(name).singleOrNull()

    fun hasLocalFunctions(name: String): Boolean = functions.containsKey(name)

    fun localFunctions(): Map<String, List<DefType>> = functions

    fun addVariableOrError(ixApi: IxApi, name: String, type: Type?, file: File, node: Node) =
        addVariableOrError(name, type) { RedeclarationException().send(ixApi, file, node, name) }

    fun addVariableOrError(ixApi: IxApi, name: String, type: Type?, file: SourceFile, node: Node) =
        addVariableOrError(name, type) { RedeclarationException().send(ixApi, file, node, name) }

    private inline fun addVariableOrError(name: String, type: Type?, onConflict: () -> Unit) {
        if (getVariable(name) != null || getFunctions(name).isNotEmpty()) onConflict()
        else addVariable(name, type)
    }

    fun addType(name: String, type: Type) {
        types[name] = type
    }

    fun getType(name: String): Type? = types[name] ?: parent?.getType(name)

    fun hasLocalVariable(name: String): Boolean = variables.containsKey(name)

    fun getVariable(name: String): Type? = when {
        name in variables -> variables.getValue(name).type
        name in functions -> functions.getValue(name).singleOrNull()
        else -> parent?.getVariable(name)
    }

    fun getVariableMutability(name: String): Mutability? =
        variables[name]?.mutability ?: parent?.getVariableMutability(name)

    inline fun <reified T> getVariableTyped(name: String): T? = getVariable(name) as? T

    fun setVariableMutability(name: String, mutability: Mutability) {
        variables[name]?.mutability = mutability
    }

    fun setVariableType(name: String, type: Type?) {
        val binding = variables[name]
        if (binding != null) binding.type = type else parent?.setVariableType(name, type)
    }
}
