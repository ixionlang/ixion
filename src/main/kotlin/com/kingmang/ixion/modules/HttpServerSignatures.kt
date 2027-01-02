package com.kingmang.ixion.modules

import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.TypeSyntax
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TupleType

/** The native wire format uses Core data only; no HttpExchange escapes into Ixion. */
internal object HttpServerSignatures {
    /** Tuple type for one header or query parameter. */
    val pair = TupleType(listOf(PrimitiveType.STRING, PrimitiveType.STRING))

    /** List type shared by headers and query parameters. */
    val pairs = ListType(pair)

    /** Tuple passed to the native server callback. */
    val request = TupleType(listOf(PrimitiveType.STRING, PrimitiveType.STRING, pairs, pairs, PrimitiveType.STRING))

    /** Tuple expected from the native server callback. */
    val response = TupleType(listOf(PrimitiveType.INT, pairs, PrimitiveType.STRING))

    /** Installs the checked handler and result types on the native declaration. */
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
