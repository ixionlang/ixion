package com.kingmang.ixion.runtime

/** Adapts Ixion data values for JVM iteration. */
object DataIterables {
    /** Iterates through the UTF-16 code units of [value] in order. */
    @JvmStatic fun characters(value: String): Iterable<Char> = value.asIterable()
}
