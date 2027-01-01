package com.kingmang.ixion.modules

import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType

/** A nominal, immutable JSON tree shared by native code and both backends. */
internal object JsonTypes {
    private val declaration = AdtDeclaration(DeclarationId("<json>", "Value", DeclarationKind.ADT), emptyList())
    val value = declaration.applied(emptyList())
    val member = TupleType(listOf(PrimitiveType.STRING, value))
    init {
        declaration.variants.addAll(listOf(
            AdtVariant("Null", emptyList()),
            AdtVariant("Bool", listOf("value" to PrimitiveType.BOOLEAN)),
            AdtVariant("Number", listOf("literal" to PrimitiveType.STRING)),
            AdtVariant("String", listOf("value" to PrimitiveType.STRING)),
            AdtVariant("Array", listOf("values" to ListType(value))),
            AdtVariant("Object", listOf("members" to ListType(member)))
        ))
    }

    @JvmOverloads
    fun signature(function: DefType, prelude: PreludeBindings = PreludeTypes.defaults) {
        val (parameters, returns) = when (function.name) {
            "parse" -> listOf("text" to PrimitiveType.STRING) to prelude.resultOf(value, PrimitiveType.STRING)
            "stringify" -> listOf("value" to value) to prelude.resultOf(PrimitiveType.STRING, PrimitiveType.STRING)
            "get" -> listOf("value" to value, "key" to PrimitiveType.STRING) to prelude.optionOf(value)
            else -> error("Missing JSON signature: ${function.name}")
        }
        function.parameters.clear()
        function.parameters.addAll(parameters)
        function.returnType = returns
    }
}
