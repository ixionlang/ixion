package com.kingmang.ixion.typechecker

import com.kingmang.ixion.types.PrimitiveType

/** Resolves source spellings reserved for built-in types. */
object BuiltinNames {
    /** Finds the built-in type for a source name, if any. */
    fun lookup(value: String): PrimitiveType? {
        return when (value) {
            "int" -> PrimitiveType.INT
            "char" -> PrimitiveType.CHAR
            "float" -> PrimitiveType.FLOAT
            "double" -> PrimitiveType.DOUBLE
            "bool" -> PrimitiveType.BOOLEAN
            "string" -> PrimitiveType.STRING
            "any" -> PrimitiveType.ANY
            "void" -> PrimitiveType.UNIT
            else -> null
        }
    }
}
