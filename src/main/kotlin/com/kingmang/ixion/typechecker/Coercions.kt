package com.kingmang.ixion.typechecker

import com.kingmang.ixion.codegen.descriptor
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeRelations
import com.kingmang.ixion.types.UnionType

/** Shared decisions for conversions at typed boundaries in both JVM backends. */
object Coercions {
    /** Finds the declared alternative corresponding to the unique semantic injection target. */
    fun unionTarget(expected: UnionType, actual: Type): Type {
        val type = expected.identity
        val source = actual.identity
        val target = if (type is UnionType) TypeRelations.injectionTarget(type, source)
        else type.takeIf {
            TypeRelations.isAssignable(it, source)
        }
        requireNotNull(target) {
            "No unique union injection from $actual to $expected"
        }
        return expected.alternatives.first {
            it.identity == target
        }
    }

    /** Numeric remapping is necessary when a union value crosses into a wider union. */
    fun unionMapping(expected: UnionType, actual: UnionType): String {
        if (expected.identity == PrimitiveType.ANY) {
            return ""
        }
        return actual.alternatives.mapNotNull { source ->
            val target = unionTarget(expected, source)
            if (source.identity == target.identity) {
                null
            } else {
                "${source.descriptor}:${target.descriptor}"
            }
        }.joinToString(";")
    }
}
