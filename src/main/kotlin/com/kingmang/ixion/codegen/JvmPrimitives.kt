package com.kingmang.ixion.codegen

import com.kingmang.ixion.types.PrimitiveType
import org.objectweb.asm.Type
import org.objectweb.asm.commons.GeneratorAdapter

/** Emits conversions between primitive JVM values and their object wrappers. */
internal object JvmPrimitives {
    /** Wraps the primitive at the top of the stack. */
    fun box(ga: GeneratorAdapter, type: PrimitiveType) {
        if (type.isNumeric || type == PrimitiveType.BOOLEAN) {
            ga.valueOf(Type.getType(type.descriptor))
        }
    }

    /** Extracts a primitive value from its wrapper. */
    fun unbox(ga: GeneratorAdapter, type: PrimitiveType) {
        val wrapper = Type.getType(type.typeClass.kotlin.javaObjectType)
        ga.checkCast(wrapper)
        if (type.typeClass.isPrimitive) {
            ga.visitMethodInsn(
                org.objectweb.asm.Opcodes.INVOKEVIRTUAL,
                wrapper.internalName,
                type.typeClass.name + "Value",
                "()" + type.descriptor,
                false
            )
        }
    }

    /** Emits the JVM conversion between numeric representations. */
    fun convert(ga: GeneratorAdapter, from: PrimitiveType, to: PrimitiveType) {
        if (from != to) ga.cast(Type.getType(from.descriptor), Type.getType(to.descriptor))
    }

    /** Pushes a numeric one in the representation needed for increment or decrement. */
    fun pushOne(ga: GeneratorAdapter, type: PrimitiveType) {
        when (type) {
            PrimitiveType.INT, PrimitiveType.CHAR -> ga.push(1)
            PrimitiveType.FLOAT -> ga.push(1.0f)
            PrimitiveType.DOUBLE -> ga.push(1.0)
            else -> error("Cannot increment $type")
        }
    }
}
