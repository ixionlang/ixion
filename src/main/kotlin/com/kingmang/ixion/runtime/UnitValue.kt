package com.kingmang.ixion.runtime

/** Boxed representation for unit in data and erased JVM signatures. */
object UnitValue {
    /** Returns the source spelling of the unit value. */
    override fun toString(): String = "()"
}
