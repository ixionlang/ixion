package com.kingmang.ixion.runtime

/** Per-compilation declarations. Native modules rely on these payloads and variant names. */
class PreludeBindings(val exports: Map<String, IxType>) {
    val option = requireEnum("Option", 1, "None" to null, "Some" to 0)
    val result = requireEnum("Result", 2, "Ok" to 0, "Err" to 1)

    fun optionOf(element: IxType) = option.applied(listOf(element))
    fun resultOf(value: IxType, error: IxType) = result.applied(listOf(value, error))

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
