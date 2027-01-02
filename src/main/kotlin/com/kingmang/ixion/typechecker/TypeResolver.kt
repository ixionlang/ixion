package com.kingmang.ixion.typechecker

import com.kingmang.ixion.codegen.JvmCompatibility
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeRelations

/** Checks argument compatibility for language and native calls. */
object TypeResolver {
    /** Tests whether [arg] can be passed to [par], consulting JVM rules for external types. */
    @JvmStatic
    fun typesMatch(par: Type, arg: Type): Boolean {
        if (par is ExternalType) {
            JvmCompatibility.accepts(par, arg)?.let { return it }
        }
        return TypeRelations.isAssignable(par.identity, arg.identity)
    }
}
