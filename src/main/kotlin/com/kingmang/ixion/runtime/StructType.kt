package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.AppliedType
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.DeclaredType
import com.kingmang.ixion.types.Type
import java.io.Serializable

open class StructType(
    override var name: String,
    open val parameters: MutableList<Pair<String, Type>>,
    open val generics: MutableList<String>,
    val declarationId: DeclarationId = DeclarationId("", name, DeclarationKind.STRUCT)
) : DeclaredType, Serializable {
    open var qualifiedName: String? = null
    open var parentName: String? = null

    override fun equals(other: Any?): Boolean =
        other is StructType && other !is AppliedStructType && this !is AppliedStructType && declarationId == other.declarationId

    override val identity get() = AppliedType(declarationId)

    fun hasGenerics() = generics.isNotEmpty()

    // Printing a recursive declaration must not expand its fields recursively.
    override fun toString(): String =
        (if (declarationId.module.isEmpty()) "" else "${declarationId.module}::") + declarationId.name

    override fun hashCode(): Int = declarationId.hashCode()
}
