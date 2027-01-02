package com.kingmang.ixion.codegen

import com.kingmang.ixion.runtime.*
import com.kingmang.ixion.runtime.CollectionUtil.IxListWrapper
import com.kingmang.ixion.types.ExternalType
import com.kingmang.ixion.types.ListType
import com.kingmang.ixion.types.Type

/** JVM class resolved without initialization, or null if unavailable. */
internal val ExternalType.foundClass: Class<*>?
    get() = try {
        Class.forName(qualifiedName, false, JvmCompatibility::class.java.classLoader)
    } catch (_: ClassNotFoundException) {
        null
    }

/** Checks compatibility at the boundary between Ixion and native JVM signatures. */
internal object JvmCompatibility {
    /** Null delegates primitive conversions to the language rules. */
    fun accepts(parameter: ExternalType, argument: Type): Boolean? {
        val target = parameter.foundClass ?: return false
        return when {
            argument is ExternalType -> target.isAssignableFrom(argument.foundClass ?: return false)
            argument is LambdaType -> target.isAssignableFrom(argument.functionalInterface)
            argument is ListType -> target == IxListWrapper::class.java || target == Any::class.java
            target == Any::class.java -> true
            else -> null
        }
    }
}
