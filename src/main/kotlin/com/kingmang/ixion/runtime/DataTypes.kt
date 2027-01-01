package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.AppliedType
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType

class AdtDeclaration(val id: DeclarationId, val parameters: List<TypeParameter>) {
    val variants: MutableList<AdtVariant> = arrayListOf()
    fun applied(arguments: List<Type>) = AdtType(this, arguments.toList())
}

data class AdtVariant(val name: String, val fields: List<Pair<String, Type>>)
class AdtType(val declaration: AdtDeclaration, val arguments: List<Type>) : DeclaredType {
    override val identity get() = AppliedType(declaration.id, arguments.map { it.identity })
    override val name: String
        get() = declaration.id.name + if (arguments.isEmpty()) "" else arguments.joinToString(
            ", ",
            "[",
            "]"
        )

    fun fields(variant: AdtVariant): List<Pair<String, Type>> {
        require(arguments.size == declaration.parameters.size)
        val map = declaration.parameters.zip(arguments).toMap()
        return variant.fields.map {
            it.first to TypeSubstitution.apply(it.second, map)
        }
    }

    override fun equals(other: Any?): Boolean =
        other is AdtType && declaration.id == other.declaration.id && arguments == other.arguments

    override fun hashCode(): Int = 31 * declaration.id.hashCode() + arguments.hashCode()
    override fun toString(): String = name
}

class ConstructorType(val owner: AdtDeclaration, val variant: AdtVariant, val arguments: List<Type>? = null) :
    DeclaredType {
    override val identity get() = AppliedType(owner.id, arguments.orEmpty().map { it.identity })
    override val name: String get() = "${owner.id.name}::${variant.name}"
}

class AppliedStructType(val base: StructType, val arguments: List<Type>) : StructType(
    base.name, arrayListOf(), arrayListOf(), base.declarationId
) {
    override val identity get() = AppliedType(declarationId, arguments.map { it.identity })

    init {
        require(arguments.size == base.generics.size)
        qualifiedName = base.qualifiedName
        parentName = base.parentName
    }

    private val substitutions = base.generics.mapIndexed { index, name ->
        TypeParameter(base.declarationId, index, name) to arguments[index]
    }.toMap()

    // Recursive fields can be populated after a type application has been registered.
    override val parameters: MutableList<Pair<String, Type>>
        get() = base.parameters.mapTo(mutableListOf()) { (name, type) ->
            name to TypeSubstitution.apply(type, substitutions)
        }

    override fun equals(other: Any?): Boolean =
        other is AppliedStructType && declarationId == other.declarationId && arguments == other.arguments

    override fun hashCode(): Int = 31 * declarationId.hashCode() + arguments.hashCode()
}

class AliasType(val parameters: List<TypeParameter>, var body: Type) : DeclaredType {
    override val identity get() = body.identity
    override val name get() = body.name
}

object TypeSubstitution {
    fun apply(type: Type, arguments: Map<TypeParameter, Type>): Type = when (type) {
        is TypeParameter -> arguments[type] ?: type
        is AdtType -> type.declaration.applied(type.arguments.map {
            apply(it, arguments)
        })
        is AppliedStructType -> AppliedStructType(type.base, type.arguments.map {
            apply(it, arguments)
        })
        is ListType -> ListType(apply(type.element, arguments))
        is TupleType -> TupleType(type.elements.map {
            apply(it, arguments)
        })
        is LambdaType -> LambdaType(
            type.parameters.map {
                it.first to apply(it.second, arguments)
            }.toMutableList(),
            apply(type.returnType, arguments),
            type.functionalInterface
        )

        is UnionType -> UnionType.of(type.alternatives.map {
            apply(it, arguments)
        })
        else -> type
    }
}
