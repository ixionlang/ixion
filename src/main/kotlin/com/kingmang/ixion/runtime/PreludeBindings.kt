package com.kingmang.ixion.runtime

import com.kingmang.ixion.types.Type

/** Per-compilation declarations. Native modules rely on these payloads and variant names. */
class PreludeBindings(val exports: Map<String, Type>) {
    /** Option declaration from the loaded prelude. */
    val option = requireEnum("Option", 1, "None" to null, "Some" to 0)

    /** Result declaration from the loaded prelude. */
    val result = requireEnum("Result", 2, "Ok" to 0, "Err" to 1)

    /** Specializes Option for the supplied element type. */
    fun optionOf(element: Type) = option.applied(listOf(element))

    /** Specializes Result for the supplied success and error types. */
    fun resultOf(value: Type, error: Type) = result.applied(listOf(value, error))

    /** Resolves a required prelude enum and validates its declaration. */
    private fun requireEnum(name: String, arity: Int, vararg variants: Pair<String, Int?>): AdtDeclaration {
        val declaration = (exports[name] as? AdtType)?.declaration
            ?: error("Missing public enum $name in stdlib/prelude.ix")
        check(declaration.parameters.size == arity && declaration.variants.size == variants.size &&
            variants.all { (variant, index) ->
                val fields = declaration.variants.singleOrNull { it.name == variant }?.fields
                fields?.map { it.second } == listOfNotNull(index?.let { declaration.parameters[it] })
            }) { "Incompatible $name declaration in stdlib/prelude.ix" }
        return declaration
    }
}
