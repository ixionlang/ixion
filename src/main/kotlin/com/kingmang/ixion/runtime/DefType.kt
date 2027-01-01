package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.FunctionType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter

interface CallableType : DeclaredType {
    override val identity get() = FunctionType(parameters.map { it.second.identity }, returnType.identity)

    val parameters: MutableList<Pair<String, Type>>
    var returnType: Type
}

data class NativeBinding(
    val owner: String,
    val methodName: String,
    val descriptor: String,
    val takesTypeTags: Boolean
)

class DefType(
    override val name: String,
    override val parameters: MutableList<Pair<String, Type>>,
    val generics: MutableList<String> = mutableListOf(),
    val declarationId: DeclarationId = DeclarationId("", name, DeclarationKind.FUNCTION),
    val native: NativeBinding? = null
) : CallableType {
    override var returnType: Type = PrimitiveType.UNIT

    val takesTypeTags get() = native?.takesTypeTags ?: hasGenerics()
    val methodName get() = native?.methodName ?: "_$name"
    val owner get() = native?.owner ?: declarationId.module

    fun parameterTypes(arguments: Map<String, Type>): List<Type> {
        val substitutions = generics.mapIndexed { index, name ->
            val parameter = TypeParameter(declarationId, index, name)
            parameter to (arguments[name] ?: parameter)
        }.toMap()
        return parameters.map { TypeSubstitution.apply(it.second, substitutions) }
    }

    fun hasGenerics() = generics.isNotEmpty()

    override fun toString(): String {
        val args = parameters.joinToString { (name, type) -> "$name $type" }
        return "def $name($args) $returnType"
    }
}
