package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.AppliedType
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.TupleType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter
import com.kingmang.ixion.types.UnionType

/** Shared definition of an algebraic type, registered before recursive fields are resolved. */
class AdtDeclaration(val id: DeclarationId, val parameters: List<TypeParameter>) {
    /** Variants populated during declaration resolution. */
    val variants: MutableList<AdtVariant> = arrayListOf()

    /** Creates an application with a snapshot of the type arguments. */
    fun applied(arguments: List<Type>) = AdtType(this, arguments.toList())
}

/** A named alternative with payload fields in constructor order. */
data class AdtVariant(val name: String, val fields: List<Pair<String, Type>>)

/** An algebraic declaration paired with the type arguments at a particular use. */
class AdtType(val declaration: AdtDeclaration, val arguments: List<Type>) : DeclaredType {
    /** Nominal key derived from the declaration and argument identities. */
    override val identity get() = AppliedType(declaration.id, arguments.map { it.identity })

    /** Display name including any supplied type arguments. */
    override val name: String
        get() = declaration.id.name + if (arguments.isEmpty()) "" else arguments.joinToString(
            ", ",
            "[",
            "]"
        )

    /** Substitutes this application's arguments into the selected variant's fields. */
    fun fields(variant: AdtVariant): List<Pair<String, Type>> {
        require(arguments.size == declaration.parameters.size)
        val map = declaration.parameters.zip(arguments).toMap()
        return variant.fields.map {
            it.first to TypeSubstitution.apply(it.second, map)
        }
    }

    /** Compares the declaration identity and ordered arguments. */
    override fun equals(other: Any?): Boolean =
        other is AdtType && declaration.id == other.declaration.id && arguments == other.arguments

    /** Computes a hash from the declaration identity and ordered arguments. */
    override fun hashCode(): Int = 31 * declaration.id.hashCode() + arguments.hashCode()

    /** Returns the type name used in diagnostics. */
    override fun toString(): String = name
}

/** Reference to a variant constructor with optional explicit type arguments. */
class ConstructorType(val owner: AdtDeclaration, val variant: AdtVariant, val arguments: List<Type>? = null) :
    DeclaredType {
    /** Semantic identity of the constructed type. */
    override val identity get() = AppliedType(owner.id, arguments.orEmpty().map { it.identity })

    /** Qualified constructor name for diagnostics. */
    override val name: String get() = "${owner.id.name}::${variant.name}"
}

/** A structure specialized with arguments in declaration order. */
class AppliedStructType(val base: StructType, val arguments: List<Type>) : StructType(
    base.name, arrayListOf(), arrayListOf(), base.declarationId
) {
    /** Nominal key including the specialized argument identities. */
    override val identity get() = AppliedType(declarationId, arguments.map { it.identity })

    init {
        require(arguments.size == base.generics.size)
        qualifiedName = base.qualifiedName
        parentName = base.parentName
    }

    /** Maps each parameter of the base declaration to its supplied argument. */
    private val substitutions = base.generics.mapIndexed { index, name ->
        TypeParameter(base.declarationId, index, name) to arguments[index]
    }.toMap()

    /** Computes specialized fields on demand so recursive declarations can finish resolving. */
    // Recursive fields can be populated after a type application has been registered.
    override val parameters: MutableList<Pair<String, Type>>
        get() = base.parameters.mapTo(mutableListOf()) { (name, type) ->
            name to TypeSubstitution.apply(type, substitutions)
        }

    /** Compares the declaration identity and ordered arguments. */
    override fun equals(other: Any?): Boolean =
        other is AppliedStructType && declarationId == other.declarationId && arguments == other.arguments

    /** Computes a hash from the declaration identity and ordered arguments. */
    override fun hashCode(): Int = 31 * declarationId.hashCode() + arguments.hashCode()
}

/** A parameterized alias whose body supplies its semantic identity. */
class AliasType(val parameters: List<TypeParameter>, var body: Type) : DeclaredType {
    /** Identity of the expanded alias body. */
    override val identity get() = body.identity

    /** Display name of the expanded type. */
    override val name get() = body.name
}

/** Specializes resolved types while retaining their runtime declarations. */
object TypeSubstitution {
    /** Replaces bound parameters recursively and normalizes any resulting union. */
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
