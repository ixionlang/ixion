package com.kingmang.ixion.runtime

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.semantic.PreludeLoader
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter

/** Compatibility API for JVM clients compiled before prelude declarations moved to Ixion. */
object PreludeTypes {
    fun declaration(
        name: String,
        names: List<String>,
        variants: (List<TypeParameter>) -> List<AdtVariant>
    ): AdtDeclaration {
        val id = DeclarationId("<prelude>", name, DeclarationKind.ADT)
        val parameters = names.mapIndexed { i, parameter ->
            TypeParameter(id, i, parameter)
        }
        return AdtDeclaration(id, parameters).also {
            it.variants.addAll(variants(parameters))
        }
    }

    internal val defaults by lazy { PreludeLoader.load(IxApi()) }
    val option: AdtDeclaration get() = defaults.option
    fun option(element: Type): AdtType = defaults.optionOf(element)
}
