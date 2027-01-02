package com.kingmang.ixion.runtime

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.semantic.PreludeLoader
import com.kingmang.ixion.types.DeclarationId
import com.kingmang.ixion.types.DeclarationKind
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeParameter

/** Compatibility API for JVM clients compiled before prelude declarations moved to Ixion. */
object PreludeTypes {
    /** Creates a prelude declaration and builds its variants with scoped type parameters. */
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

    /** Parsed prelude shared by callers without a compilation session. */
    internal val defaults by lazy { PreludeLoader.load(IxApi()) }

    /** Default declaration of the optional value type. */
    val option: AdtDeclaration get() = defaults.option

    /** Builds an optional value type using the default prelude. */
    fun option(element: Type): AdtType = defaults.optionOf(element)
}
