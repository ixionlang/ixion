package com.kingmang.ixion.api

import com.kingmang.ixion.api.IxionConstant.Mutability
import com.kingmang.ixion.exception.RedeclarationException
import com.kingmang.ixion.parser.Node
import com.kingmang.ixion.runtime.DefType
import com.kingmang.ixion.types.Type
import java.io.File

/** Stores bindings for one lexical scope. Lookup proceeds through [parent] when a name is absent locally. */
class Context {
    /** Tracks a variable while its inferred type and assignment permissions are established. */
    private data class Binding(var type: Type?, var mutability: Mutability)

    /** Local bindings, including those awaiting type inference. */
    private val variables = linkedMapOf<String, Binding>()

    /** Overloads grouped by their source name. */
    private val functions = linkedMapOf<String, MutableList<DefType>>()

    /** Local type namespace, independent of value names. */
    private val types = linkedMapOf<String, Type>()

    /** Enclosing lexical scope, or null at the module root. */
    var parent: Context? = null

    /** Installs an immutable local binding, optionally leaving its type for inference. */
    fun addVariable(name: String, type: Type?) {
        variables[name] = Binding(type, Mutability.IMMUTABLE)
    }

    /** Appends a signature to the local overload set. */
    fun addFunction(name: String, type: DefType) {
        functions.getOrPut(name) {
            arrayListOf()
        }.add(type)
    }

    /** Returns the nearest overload set, or an empty list if the name is unknown. */
    fun getFunctions(name: String): List<DefType> =
        functions[name] ?: parent?.getFunctions(name).orEmpty()

    /** Returns the only visible overload, or null for missing or ambiguous names. */
    fun getFunction(name: String): DefType? =
        getFunctions(name).singleOrNull()

    /** Checks for overloads declared directly in this scope. */
    fun hasLocalFunctions(name: String): Boolean = functions.containsKey(name)

    /** Returns this scope's overload groups without inherited functions. */
    fun localFunctions(): Map<String, List<DefType>> = functions

    /** Reports a conflicting name at [node] or installs the new binding. */
    fun addVariableOrError(ixApi: IxApi, name: String, type: Type?, file: File, node: Node) =
        addVariableOrError(name, type) { RedeclarationException().send(ixApi, file, node, name) }

    /** Reports a conflicting name at [node] or installs the new binding. */
    fun addVariableOrError(ixApi: IxApi, name: String, type: Type?, file: SourceFile, node: Node) =
        addVariableOrError(name, type) { RedeclarationException().send(ixApi, file, node, name) }

    /** Invokes [onConflict] if a visible value or function already occupies the name. */
    private inline fun addVariableOrError(name: String, type: Type?, onConflict: () -> Unit) {
        if (getVariable(name) != null || getFunctions(name).isNotEmpty()) onConflict()
        else addVariable(name, type)
    }

    /** Registers a local type under its source name. */
    fun addType(name: String, type: Type) {
        types[name] = type
    }

    /** Looks up a type starting in the innermost scope. */
    fun getType(name: String): Type? = types[name] ?: parent?.getType(name)

    /** Checks whether a variable is declared directly in this scope. */
    fun hasLocalVariable(name: String): Boolean = variables.containsKey(name)

    /** Resolves a variable or an unambiguous function value, respecting local shadowing. */
    fun getVariable(name: String): Type? = when {
        name in variables -> variables.getValue(name).type
        name in functions -> functions.getValue(name).singleOrNull()
        else -> parent?.getVariable(name)
    }

    /** Finds the assignment permissions of the nearest variable binding. */
    fun getVariableMutability(name: String): Mutability? =
        variables[name]?.mutability ?: parent?.getVariableMutability(name)

    /** Returns the visible binding type if it is an instance of [T]. */
    inline fun <reified T> getVariableTyped(name: String): T? = getVariable(name) as? T

    /** Changes assignment permissions only for a local binding. */
    fun setVariableMutability(name: String, mutability: Mutability) {
        variables[name]?.mutability = mutability
    }

    /** Updates the nearest declaration of [name] after inference. */
    fun setVariableType(name: String, type: Type?) {
        val binding = variables[name]
        if (binding != null) binding.type = type else parent?.setVariableType(name, type)
    }
}
