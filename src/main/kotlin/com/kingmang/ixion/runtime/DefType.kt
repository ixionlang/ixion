package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.FunctionType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter

/** Common signature of named functions and lambda values. */
interface CallableType : DeclaredType {
    /** Structural signature independent of parameter names. */
    override val identity get() = FunctionType(parameters.map { it.second.identity }, returnType.identity)

    /** Ordered parameter names and their resolved types. */
    val parameters: MutableList<Pair<String, Type>>

    /** Result type established during declaration or lambda analysis. */
    var returnType: Type
}

/** JVM owner, method descriptor and calling convention of a native function. */
data class NativeBinding(
    val owner: String,
    val methodName: String,
    val descriptor: String,
    val takesTypeTags: Boolean
)

/** Resolved signature of an Ixion function or a native module operation. */
class DefType(
    override val name: String,
    override val parameters: MutableList<Pair<String, Type>>,
    val generics: MutableList<String> = mutableListOf(),
    val declarationId: DeclarationId = DeclarationId("", name, DeclarationKind.FUNCTION),
    val native: NativeBinding? = null
) : CallableType {
    /** Declared result, defaulting to unit. */
    override var returnType: Type = PrimitiveType.UNIT

    /** Whether a caller must supply a hidden array of runtime type tags. */
    val takesTypeTags get() = native?.takesTypeTags ?: hasGenerics()

    /** Native method name or the generated name prefixed with an underscore. */
    val methodName get() = native?.methodName ?: "_$name"

    /** JVM owner of the implementation. */
    val owner get() = native?.owner ?: declarationId.module

    /** Specializes formal parameter types using the supplied generic arguments. */
    fun parameterTypes(arguments: Map<String, Type>): List<Type> {
        val substitutions = generics.mapIndexed { index, name ->
            val parameter = TypeParameter(declarationId, index, name)
            parameter to (arguments[name] ?: parameter)
        }.toMap()
        return parameters.map { TypeSubstitution.apply(it.second, substitutions) }
    }

    /** Checks whether the declaration introduces type parameters. */
    fun hasGenerics() = generics.isNotEmpty()

    /** Formats the function name, parameters and return type. */
    override fun toString(): String {
        val args = parameters.joinToString { (name, type) -> "$name $type" }
        return "def $name($args) $returnType"
    }
}
