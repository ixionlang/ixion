package com.kingmang.ixion.types

/** Directed language-level relations. JVM representation is not evidence of assignability. */
object TypeRelations {
    /** Numeric promotion order from character through double precision. */
    private val numericOrder = listOf(PrimitiveType.CHAR, PrimitiveType.INT, PrimitiveType.FLOAT, PrimitiveType.DOUBLE)

    /**
     * Checks directed assignment after rejecting unresolved types. Every alternative of a source union
     * must fit.
     *
     * @param expected Destination type of the binding or parameter.
     * @param actual Type of the supplied value.
     * @return Whether the value can be assigned without an explicit cast.
     */
    fun isAssignable(expected: Type, actual: Type): Boolean {
        if (!isResolved(expected) || !isResolved(actual)) {
            return false
        }
        if (actual == PrimitiveType.NEVER) {
            return true
        }
        if (expected == actual) {
            return true
        }
        if (expected == PrimitiveType.ANY) {
            return true
        }
        if (actual == PrimitiveType.ANY) {
            return false
        }
        if (actual is UnionType) {
            return actual.alternatives.all {
                isAssignable(expected, it)
            }
        }
        if (expected is UnionType) {
            return injectionTarget(expected, actual) != null
        }
        return canWiden(expected, actual)
    }

    /** Checks that all nested type references have been resolved. */
    private fun isResolved(type: Type): Boolean = when (type) {
        is UnresolvedType -> false
        is AppliedType -> type.arguments.all(::isResolved)
        is ListType -> isResolved(type.element)
        is TupleType -> type.elements.all(::isResolved)
        is FunctionType -> type.parameters.all(::isResolved) && isResolved(type.result)
        is UnionType -> type.alternatives.all(::isResolved)
        else -> true
    }

    /** Checks whether [actual] is numeric and no wider than [expected]. */
    fun canWiden(expected: Type, actual: Type): Boolean {
        val from = numericOrder.indexOf(actual)
        val to = numericOrder.indexOf(expected)
        return from in 0..to
    }

    /** Exact matches win; two widening candidates are ambiguous, even if one is narrower. */
    fun injectionTarget(expected: UnionType, actual: Type): Type? {
        if (actual in expected.alternatives) {
            return actual
        }
        return expected.alternatives.singleOrNull {
            isAssignable(it, actual)
        }
    }

    /** Ignores never, joins numeric values at their widest type and forms a union for heterogeneous results. */
    fun commonType(types: Iterable<Type>): Type {
        val values = types.filter {
            it != PrimitiveType.NEVER
        }.distinct()
        if (values.isEmpty()) {
            return PrimitiveType.NEVER
        }
        if (values.size == 1) {
            return values.single()
        }
        if (values.all {
            it in numericOrder
        }) {
            return numericOrder[values.maxOf {
                numericOrder.indexOf(it)
            }]
        }
        return UnionType.of(values)
    }

    /** Replaces scoped parameters recursively and normalizes unions after substitution. */
    fun substitute(type: Type, arguments: Map<TypeParameter, Type>): Type = when (type) {
        is TypeParameter -> arguments[type] ?: type
        is AppliedType -> AppliedType(type.declaration, type.arguments.map {
            substitute(it, arguments)
        })
        is ListType -> ListType(substitute(type.element, arguments))
        is TupleType -> TupleType(type.elements.map {
            substitute(it, arguments)
        })
        is FunctionType -> FunctionType(
            type.parameters.map {
                substitute(it, arguments)
            },
            substitute(type.result, arguments)
        )

        is UnionType -> UnionType.of(type.alternatives.map {
            substitute(it, arguments)
        })
        else -> type
    }
}
