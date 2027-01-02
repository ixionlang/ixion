package com.kingmang.ixion.modules

import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.typechecker.TypeSyntax
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.PrimitiveType
import com.kingmang.ixion.types.TypeParameter
import java.lang.reflect.Method
import org.objectweb.asm.Type
import com.kingmang.ixion.types.Type as LanguageType

/** Maps native module names to JVM implementations and Ixion signatures. */
object Modules {
    /** Registry of built-in module implementations. */
    val modules: MutableMap<String?, Class<*>?> = HashMap()

    init {
        modules["std"] = Prelude::class.java
        modules["http"] = HttpModule::class.java
        modules["async"] = AsyncModule::class.java
        modules["strings"] = StringModule::class.java
        modules["http_server"] = HttpServerModule::class.java
        modules["json"] = JsonModule::class.java
    }

    /** Builds callable declarations for the public operations of a native module. */
    @JvmStatic
    @JvmOverloads
    fun getExports(module: String?, prelude: PreludeBindings = PreludeTypes.defaults): MutableList<DefType?> {
        val owner = modules[module] ?: return mutableListOf()
        val exports = mutableListOf<DefType?>()
        for (method in owner.methods) {
            if (method.declaringClass == Any::class.java || method.isSynthetic) continue

            val name = method.name.removePrefix("_")
            val binding = NativeBinding(
                Type.getInternalName(owner),
                method.name,
                Type.getMethodDescriptor(method),
                takesTypeTags = module == "std" && name == "map"
            )
            val function = DefType(
                name,
                getPairs(method),
                declarationId = DeclarationId(module!!, name, DeclarationKind.FUNCTION),
                native = binding
            )
            function.returnType = mapJavaType(method.returnType)
            when (module) {
                "std" -> if (name == "panic") {
                    function.parameters.clear()
                    function.parameters.add("message" to PrimitiveType.STRING)
                    function.returnType = PrimitiveType.NEVER
                } else {
                    listSignature(function, prelude)
                }
                "http_server" -> HttpServerSignatures.apply(function, prelude)
                "json" -> JsonTypes.signature(function, prelude)
                "strings" -> if (name == "split") function.returnType = ListType(PrimitiveType.STRING)
            }
            exports.add(function)
        }
        return exports
    }

    /** Returns the type declarations exported by a built-in module. */
    fun getTypes(module: String): Map<String, LanguageType> =
        if (module == "json") mapOf("Value" to JsonTypes.value) else emptyMap()

    /** Explicit Ixion signatures; reflection supplies only the physical JVM ABI. */
    private fun listSignature(function: DefType, prelude: PreludeBindings) {
        val names = when (function.name) {
            "map", "fold" -> listOf("A", "B")
            "len", "append", "concat", "get", "updated", "filter" -> listOf("T")
            else -> return
        }
        function.generics.addAll(names)
        val types = names.mapIndexed { i, name ->
            TypeParameter(function.declarationId, i, name)
        }
        val a = types[0]
        val list = ListType(a)
        fun callback(parameters: List<LanguageType>, result: LanguageType) = LambdaType(
            parameters.mapIndexed { i, type ->
                "p$i" to type
            }.toMutableList(), result, TypeSyntax.interfaceFor(parameters.size))
        val parameters: List<Pair<String, LanguageType>> = when (function.name) {
            "len" -> listOf("values" to list)
            "append" -> listOf("values" to list, "value" to a)
            "concat" -> listOf("left" to list, "right" to list)
            "get" -> listOf("values" to list, "index" to PrimitiveType.INT)
            "updated" -> listOf("values" to list, "index" to PrimitiveType.INT, "value" to a)
            "map" -> listOf("values" to list, "transform" to callback(listOf(a), types[1]))
            "filter" -> listOf("values" to list, "predicate" to callback(listOf(a), PrimitiveType.BOOLEAN))
            "fold" -> listOf("values" to list, "initial" to types[1], "transform" to callback(listOf(types[1], a), types[1]))
            else -> error("Unknown list function")
        }
        function.parameters.clear()
        function.parameters.addAll(parameters)
        function.returnType = when (function.name) {
            "len" -> PrimitiveType.INT
            "get" -> prelude.optionOf(a)
            "updated" -> prelude.optionOf(list)
            "map" -> ListType(types[1])
            "fold" -> types[1]
            else -> list
        }
    }

    /** Derives ordered parameter names and types from a reflected JVM method. */
    private fun getPairs(method: Method): ArrayList<Pair<String, LanguageType>> {
        val parameters = ArrayList<Pair<String, LanguageType>>()
        for (p in method.parameterTypes) {
            parameters.add(Pair("_", mapJavaType(p)))
        }
        return parameters
    }

    /** Translates a JVM class into its corresponding Ixion type. */
    private fun mapJavaType(type: Class<*>): LanguageType {
        return when (type) {
            Integer.TYPE,
            Integer::class.java -> PrimitiveType.INT

            java.lang.Float.TYPE,
            java.lang.Float::class.java -> PrimitiveType.FLOAT

            java.lang.Double.TYPE,
            java.lang.Double::class.java -> PrimitiveType.DOUBLE

            java.lang.Boolean.TYPE,
            java.lang.Boolean::class.java -> PrimitiveType.BOOLEAN

            Character.TYPE,
            Character::class.java -> PrimitiveType.CHAR

            java.lang.String::class.java -> PrimitiveType.STRING

            Void.TYPE,
            Void::class.java -> PrimitiveType.UNIT

            else -> ExternalType(type.name)
        }
    }
}
