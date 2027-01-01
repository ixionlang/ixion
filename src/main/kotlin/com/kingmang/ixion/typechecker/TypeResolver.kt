package com.kingmang.ixion.typechecker

import com.kingmang.ixion.codegen.JvmCompatibility
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.Type
import com.kingmang.ixion.types.TypeRelations

object TypeResolver {
    @JvmStatic
    fun typesMatch(par: Type, arg: Type): Boolean {
        if (par is ExternalType) {
            JvmCompatibility.accepts(par, arg)?.let { return it }
        }
        return TypeRelations.isAssignable(par.identity, arg.identity)
    }
}
