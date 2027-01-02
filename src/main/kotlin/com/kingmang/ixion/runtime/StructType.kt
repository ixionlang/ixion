package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.AppliedType
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.Type
import java.io.Serializable

/** Resolved structure declaration with ordered fields and a module-scoped identity. */
open class StructType(
    override var name: String,
    open val parameters: MutableList<Pair<String, Type>>,
    open val generics: MutableList<String>,
    val declarationId: DeclarationId = DeclarationId("", name, DeclarationKind.STRUCT)
) : DeclaredType, Serializable {
    /** Qualified name used to reference the generated structure. */
    open var qualifiedName: String? = null

    /** Name of the enclosing owner used during code generation. */
    open var parentName: String? = null

    /** Compares the declaration identity of unspecialized structures. */
    override fun equals(other: Any?): Boolean =
        other is StructType && other !is AppliedStructType && this !is AppliedStructType && declarationId == other.declarationId

    /** Stable nominal key independent of mutable field information. */
    override val identity get() = AppliedType(declarationId)

    /** Checks whether the structure declares type parameters. */
    fun hasGenerics() = generics.isNotEmpty()

    /** Prints the qualified name without expanding recursive fields. */
    // Printing a recursive declaration must not expand its fields recursively.
    override fun toString(): String =
        (if (declarationId.module.isEmpty()) "" else "${declarationId.module}::") + declarationId.name

    /** Computes a hash from the declaration identity of unspecialized structures. */
    override fun hashCode(): Int = declarationId.hashCode()
}
