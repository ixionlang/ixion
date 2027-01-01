package com.kingmang.ixion.typechecker

import com.kingmang.ixion.types.PrimitiveType

object BuiltinNames {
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
