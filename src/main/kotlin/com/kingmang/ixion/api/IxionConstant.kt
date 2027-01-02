package com.kingmang.ixion.api

import com.kingmang.ixion.runtime.CollectionUtil
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/** Shared source conventions and JVM symbols used during compilation. */
object IxionConstant {
    /** Ixion source file suffix. */
    @JvmStatic
    val EXT: String = ".ix"

    /** Directory for generated classes and sources. */
    @JvmStatic
    val OUT_DIR: String = ".out"

    /** ASM type for the immutable list representation. */
    @JvmStatic
    val ListWrapperType: Type? = Type.getType(CollectionUtil.IxListWrapper::class.java)

    /** ASM type used to build lists before wrapping them. */
    @JvmStatic
    val ArrayListType: Type? = Type.getType(ArrayList::class.java)

    /** ASM type for iteration over JVM collections. */
    @JvmStatic
    val IteratorType: Type? = Type.getType(MutableIterator::class.java)

    /** Erased reference type for JVM values. */
    @JvmStatic
    val ObjectType: Type? = Type.getType(Any::class.java)

    /** JVM instance initializer name. */
    @JvmStatic
    val Init: String = "<init>"

    /** JVM class initializer name. */
    @JvmStatic
    val Clinit: String = "<clinit>"

    /** Access flags for public static members. */
    @JvmStatic
    val PublicStatic: Int = Opcodes.ACC_PUBLIC + Opcodes.ACC_STATIC


    /** Whether a binding permits reassignment. */
    enum class Mutability {
        IMMUTABLE,
        MUTABLE
    }
}
