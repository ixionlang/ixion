package com.kingmang.ixion.types

import java.util.Collections

/** Semantic types deliberately contain no JVM classes, descriptors or opcodes. */
sealed interface Type {
    /** Display name used in type diagnostics. */
    val name: String get() = toString()

    /** Stable key used for semantic comparisons. */
    val identity: Type get() = this

    /** Whether the type participates in numeric promotion. */
    val isNumeric: Boolean get() = false
}

/** A resolved declaration retains its fields or bindings outside the immutable key. */
interface DeclaredType : Type {
    /** Semantic key independent of mutable declaration metadata. */
    override val identity: Type
}

/** Built-in scalar types together with unit, bottom and top. */
enum class PrimitiveType(override val isNumeric: Boolean = false) : Type {
    BOOLEAN, CHAR(true), INT(true), FLOAT(true), DOUBLE(true), STRING, UNIT, NEVER, ANY
}

/** Namespace category of a nominal declaration. */
enum class DeclarationKind {
    STRUCT, ADT, FUNCTION
}

/** Module-qualified identity that distinguishes declarations of different kinds. */
data class DeclarationId(val module: String, val name: String, val kind: DeclarationKind)

/** Generic parameter identified by its declaring owner and ordinal position. */
class TypeParameter(val owner: DeclarationId, val index: Int, override val name: String) : Type {
    /** Compares the declaring owner and parameter index. */
    override fun equals(other: Any?) = other is TypeParameter && owner == other.owner && index == other.index

    /** Computes a hash from the declaring owner and parameter index. */
    override fun hashCode() = 31 * owner.hashCode() + index

    /** Returns the type name used in diagnostics. */
    override fun toString(): String = name
}

/** Arguments are copied so a semantic type remains a stable map/set key. */
class AppliedType(val declaration: DeclarationId, arguments: List<Type> = emptyList()) : Type {
    /** Immutable snapshot of arguments in declaration order. */
    val arguments: List<Type> = immutableList(arguments)

    /** Compares the declaration and its ordered type arguments. */
    override fun equals(other: Any?) =
        other is AppliedType && declaration == other.declaration && arguments == other.arguments

    /** Computes a hash from the declaration and its ordered type arguments. */
    override fun hashCode() = 31 * declaration.hashCode() + arguments.hashCode()

    /** Returns the type name used in diagnostics. */
    override fun toString() = "${declaration.module}::${declaration.name}" +
            if (arguments.isEmpty()) "" else arguments.joinToString(", ", "[", "]")
}

/** Invariant list type with a single element type. */
data class ListType(val element: Type) : Type {
    /** List key derived from the element's semantic identity. */
    override val identity: Type get() = ListType(element.identity)

    /** Returns the type name used in diagnostics. */
    override fun toString() = "$element[]"
}

/** Nonempty ordered product type. The empty product is represented by unit. */
class TupleType(elements: List<Type>) : Type {
    init {
        require(elements.isNotEmpty()) {
            "Use unit for the empty product"
        }
    }

    /** Immutable snapshot of the component types. */
    val elements: List<Type> = immutableList(elements)

    /** Structural key built from component identities. */
    override val identity: Type get() = TupleType(elements.map { it.identity })

    /** Compares the ordered tuple components. */
    override fun equals(other: Any?) = other is TupleType && elements == other.elements

    /** Computes a hash from the ordered tuple components. */
    override fun hashCode() = elements.hashCode()

    /** Returns the type name used in diagnostics. */
    override fun toString() = elements.joinToString(", ", "(", ")")
}

/** Structural callable signature with ordered inputs and a result. */
class FunctionType(parameters: List<Type>, val result: Type) : Type {
    /** Parameter types in call order, independent of their source names. */
    val parameters: List<Type> = immutableList(parameters)

    /** Compares the ordered input types and result type. */
    override fun equals(other: Any?) = other is FunctionType && parameters == other.parameters && result == other.result

    /** Computes a hash from the ordered input types and result type. */
    override fun hashCode() = 31 * parameters.hashCode() + result.hashCode()

    /** Returns the type name used in diagnostics. */
    override fun toString() = parameters.joinToString(", ", "(", ") => $result")
}

/** Only [of] constructs unions: order, nesting and redundant alternatives disappear. */
class UnionType private constructor(alternatives: Set<Type>) : Type {
    /** Normalized union of the alternatives' semantic identities. */
    override val identity: Type get() = of(alternatives.map { it.identity })

    /** Distinct alternatives retained in encounter order for display. */
    val alternatives: Set<Type> = Collections.unmodifiableSet(LinkedHashSet(alternatives))

    /** Compares the set of alternatives independently of order. */
    override fun equals(other: Any?) = other is UnionType && alternatives == other.alternatives

    /** Computes a hash from the set of alternatives independently of order. */
    override fun hashCode() = alternatives.hashCode()

    /** Returns the type name used in diagnostics. */
    override fun toString() = alternatives.joinToString(" | ")

    companion object {
        /** Flattens nested unions, removes never and collapses empty, singleton and top cases. */
        fun of(types: Iterable<Type>): Type {
            val flattened = linkedSetOf<Type>()
            for (type in types) {
                when (type) {
                    PrimitiveType.ANY -> return PrimitiveType.ANY
                    PrimitiveType.NEVER -> Unit
                    is UnionType -> flattened.addAll(type.alternatives)
                    else -> flattened.add(type)
                }
            }
            return when (flattened.size) {
                0 -> PrimitiveType.NEVER
                1 -> flattened.single()
                else -> UnionType(flattened)
            }
        }
    }
}

/** External types have semantic names; reflection is confined to the JVM adapter. */
data class ExternalType(val qualifiedName: String) : Type {
    /** Returns the type name used in diagnostics. */
    override fun toString() = qualifiedName
}

/** Unresolved references never compare as an inferred top type. */
data class UnresolvedType(override val name: String = "<unknown>") : Type

/** Copies a collection into an unmodifiable list for use in a stable type key. */
private fun <T> immutableList(values: Collection<T>): List<T> =
    Collections.unmodifiableList(ArrayList(values))
