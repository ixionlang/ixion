package com.kingmang.ixion.runtime

/** Remap only widening numeric alternatives; unchanged alternatives retain their identity. */
object UnionCoercions {
    /** Applies the numeric conversion selected by the source descriptor in the union mapping. */
    @JvmStatic
    fun convert(value: Any, mapping: String): Any {
        val source: String
        val number: Number
        when (value) {
            is Char -> {
                source = "C"
                number = value.code
            }
            is Int -> {
                source = "I"
                number = value
            }
            is Float -> {
                source = "F"
                number = value
            }
            else -> return value
        }
        val target = mapping.split(';').firstOrNull {
            it.startsWith("$source:")
        }?.substringAfter(':') ?: return value
        return when (target) {
            "I" -> number.toInt()
            "F" -> number.toFloat()
            "D" -> number.toDouble()
            else -> error("Unsupported union conversion $source -> $target")
        }
    }
}
