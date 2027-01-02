package com.kingmang.ixion.runtime

/** Compiler-generated products expose read-only indexed access to the matching engine. */
interface IxDataValue {
    /** Returns the runtime type tag used by pattern matching. */
    fun ixType(): String

    /** Reads a field by its zero-based declaration index. */
    fun ixField(index: Int): Any?
}

/** Reads a dynamically stored field and checks its expected JVM type. */
internal inline fun <reified T : Any> IxDataValue.fieldAs(index: Int): T = ixField(index) as T

/** A runtime variant carrying its applied type tag and a snapshot of its payload. */
class AdtValue(private val tag: String, val variant: String, fields: Array<Any?>) : IxDataValue {
    /** Payload copied from the constructor arguments. */
    private val fields = fields.copyOf()

    /** Returns the applied type tag shared by variants of this type. */
    override fun ixType(): String = tag

    /** Reads one variant payload field in declaration order. */
    override fun ixField(index: Int): Any? = fields[index]

    /** Displays the payload fields in their original order. */
    override fun toString(): String = variant + fields.joinToString(", ", "(", ")")
}

/** Runtime representation of an ordered product with a structural tag. */
class TupleValue(private val tag: String, fields: Array<Any?>) : IxDataValue {
    /** Tuple elements copied in source order. */
    private val fields = fields.copyOf()

    /** Returns the tuple's structural type tag. */
    override fun ixType(): String = tag

    /** Returns the element at the given zero-based position. */
    override fun ixField(index: Int): Any? = fields[index]

    /** Displays the payload fields in their original order. */
    override fun toString(): String = fields.joinToString(", ", "(", ")")
}

/** Used only inside generated Java expressions; caught at the enclosing Ixion function. */
class CaseReturn(val value: Any?) : RuntimeException(null, null, false, false)
