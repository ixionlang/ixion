package com.kingmang.ixion.modules

import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.TypeSyntax
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType

/** The native wire format uses Core data only; no HttpExchange escapes into Ixion. */
internal object HttpServerSignatures {
    val pair = TupleType(listOf(PrimitiveType.STRING, PrimitiveType.STRING))
    val pairs = ListType(pair)
    val request = TupleType(listOf(PrimitiveType.STRING, PrimitiveType.STRING, pairs, pairs, PrimitiveType.STRING))
    val response = TupleType(listOf(PrimitiveType.INT, pairs, PrimitiveType.STRING))

    @JvmOverloads
    fun apply(function: DefType, prelude: PreludeBindings = PreludeTypes.defaults) {
        check(function.name == "serve") {
            "Missing HTTP server signature: ${function.name}"
        }
        function.parameters.clear()
        function.parameters.addAll(listOf(
            "host" to PrimitiveType.STRING,
            "port" to PrimitiveType.INT,
            "maxBodyBytes" to PrimitiveType.INT,
            "workers" to PrimitiveType.INT,
            "queueCapacity" to PrimitiveType.INT,
            "shutdownSeconds" to PrimitiveType.INT,
            "handler" to LambdaType(arrayListOf("request" to request), response, TypeSyntax.interfaceFor(1))
        ))
        function.returnType = prelude.resultOf(PrimitiveType.UNIT, PrimitiveType.STRING)
    }
}
