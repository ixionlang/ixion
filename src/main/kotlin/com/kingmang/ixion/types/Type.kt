package com.kingmang.ixion.types

import java.util.Collections

/** Semantic types deliberately contain no JVM classes, descriptors or opcodes. */
sealed interface Type {
    val name: String get() = toString()
    val identity: Type get() = this
    val isNumeric: Boolean get() = false
}

/** A resolved declaration retains its fields or bindings outside the immutable key. */
interface DeclaredType : Type {
    override val identity: Type
}

enum class PrimitiveType(override val isNumeric: Boolean = false) : Type {
    BOOLEAN, CHAR(true), INT(true), FLOAT(true), DOUBLE(true), STRING, UNIT, NEVER, ANY
}

enum class DeclarationKind {
    STRUCT, ADT, FUNCTION
}

data class DeclarationId(val module: String, val name: String, val kind: DeclarationKind)

class TypeParameter(val owner: DeclarationId, val index: Int, override val name: String) : Type {
    override fun equals(other: Any?) = other is TypeParameter && owner == other.owner && index == other.index
    override fun hashCode() = 31 * owner.hashCode() + index
    override fun toString(): String = name
}

/** Arguments are copied so a semantic type remains a stable map/set key. */
class AppliedType(val declaration: DeclarationId, arguments: List<Type> = emptyList()) : Type {
    val arguments: List<Type> = immutableList(arguments)

    override fun equals(other: Any?) =
        other is AppliedType && declaration == other.declaration && arguments == other.arguments

    override fun hashCode() = 31 * declaration.hashCode() + arguments.hashCode()
    override fun toString() = "${declaration.module}::${declaration.name}" +
            if (arguments.isEmpty()) "" else arguments.joinToString(", ", "[", "]")
}

data class ListType(val element: Type) : Type {
    override val identity: Type get() = ListType(element.identity)
    override fun toString() = "$element[]"
}

class TupleType(elements: List<Type>) : Type {
    init {
        require(elements.isNotEmpty()) {
            "Use unit for the empty product"
        }
    }

    val elements: List<Type> = immutableList(elements)
    override val identity: Type get() = TupleType(elements.map { it.identity })

    override fun equals(other: Any?) = other is TupleType && elements == other.elements
    override fun hashCode() = elements.hashCode()
    override fun toString() = elements.joinToString(", ", "(", ")")
}

class FunctionType(parameters: List<Type>, val result: Type) : Type {
    val parameters: List<Type> = immutableList(parameters)

    override fun equals(other: Any?) = other is FunctionType && parameters == other.parameters && result == other.result
    override fun hashCode() = 31 * parameters.hashCode() + result.hashCode()
    override fun toString() = parameters.joinToString(", ", "(", ") => $result")
}

/** Only [of] constructs unions: order, nesting and redundant alternatives disappear. */
class UnionType private constructor(alternatives: Set<Type>) : Type {
    override val identity: Type get() = of(alternatives.map { it.identity })
    val alternatives: Set<Type> = Collections.unmodifiableSet(LinkedHashSet(alternatives))

    override fun equals(other: Any?) = other is UnionType && alternatives == other.alternatives
    override fun hashCode() = alternatives.hashCode()
    override fun toString() = alternatives.joinToString(" | ")

    companion object {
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
    override fun toString() = qualifiedName
}

/** Unresolved references never compare as an inferred top type. */
data class UnresolvedType(override val name: String = "<unknown>") : Type

private fun <T> immutableList(values: Collection<T>): List<T> =
    Collections.unmodifiableList(ArrayList(values))
