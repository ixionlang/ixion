package com.kingmang.ixion.codegen

import com.kingmang.ixion.types.*
import org.objectweb.asm.Opcodes

/** JVM representation is a backend decision, independent of semantic type identity. */
object JvmTypeLayout {
    /** Pairs a JVM descriptor with the instructions used to load and return its values. */
    data class Layout(val descriptor: String, val loadOpcode: Int, val returnOpcode: Int)

    /** Selects a value representation, rejecting unresolved and uninhabited types. */
    fun value(type: Type): Layout = when (type) {
        PrimitiveType.BOOLEAN -> Layout("Z", Opcodes.ILOAD, Opcodes.IRETURN)
        PrimitiveType.CHAR -> Layout("C", Opcodes.ILOAD, Opcodes.IRETURN)
        PrimitiveType.INT -> Layout("I", Opcodes.ILOAD, Opcodes.IRETURN)
        PrimitiveType.FLOAT -> Layout("F", Opcodes.FLOAD, Opcodes.FRETURN)
        PrimitiveType.DOUBLE -> Layout("D", Opcodes.DLOAD, Opcodes.DRETURN)
        PrimitiveType.STRING -> reference("java/lang/String")
        PrimitiveType.ANY, is UnionType -> reference("java/lang/Object")
        PrimitiveType.UNIT -> reference("com/kingmang/ixion/runtime/UnitValue")
        PrimitiveType.NEVER -> error("never has no JVM value representation")
        is AppliedType -> {
            val id = type.declaration
            if (id.kind == DeclarationKind.ADT) {
                reference("com/kingmang/ixion/runtime/AdtValue")
            } else {
                reference(id.module.replace('\\', '/') + "$" + id.name)
            }
        }
        is ListType -> reference("com/kingmang/ixion/runtime/CollectionUtil\$IxListWrapper")
        is FunctionType -> {
            val arity = type.parameters.size
            val suffix = if (arity > 4) "N" else arity.toString()
            reference("com/kingmang/ixion/runtime/ixfunction/IxFunction$suffix")
        }
        is DeclaredType -> value(type.identity)
        is ExternalType -> {
            val name = type.qualifiedName.replace('.', '/')
            if (name.startsWith("[")) Layout(name, Opcodes.ALOAD, Opcodes.ARETURN) else reference(name)
        }
        is TypeParameter -> reference("java/lang/Object")
        is UnresolvedType -> error("Cannot generate a JVM layout for unresolved type ${type.name}")
        is TupleType -> reference("com/kingmang/ixion/runtime/TupleValue")
    }

    /** Uses a void method result for unit and never. */
    fun result(type: Type): Layout = when (type) {
        PrimitiveType.UNIT, PrimitiveType.NEVER -> Layout("V", 0, Opcodes.RETURN)
        else -> value(type)
    }

    /** Provides a reference slot even for an uninhabited type. */
    fun storage(type: Type): Layout = if (type == PrimitiveType.NEVER) reference("java/lang/Object") else value(type)

    /** Combines parameter storage descriptors with the JVM result descriptor. */
    fun methodDescriptor(parameters: List<Type>, result: Type): String =
        parameters.joinToString("", "(", ")") {
            storage(it).descriptor
        } + result(result).descriptor

    /** Builds a reference layout from a JVM internal class name. */
    private fun reference(internalName: String) = Layout("L$internalName;", Opcodes.ALOAD, Opcodes.ARETURN)
}

/** JVM descriptor used when storing this type. */
internal val Type.descriptor: String get() = JvmTypeLayout.storage(this).descriptor

/** Runtime class corresponding to this primitive value. */
internal val PrimitiveType.typeClass: Class<*> get() = when (this) {
    PrimitiveType.BOOLEAN -> Boolean::class.java
    PrimitiveType.CHAR -> Char::class.java
    PrimitiveType.INT -> Int::class.java
    PrimitiveType.FLOAT -> Float::class.java
    PrimitiveType.DOUBLE -> Double::class.java
    PrimitiveType.STRING -> String::class.java
    PrimitiveType.UNIT -> com.kingmang.ixion.runtime.UnitValue::class.java
    PrimitiveType.ANY -> Any::class.java
    PrimitiveType.NEVER -> error("never has no JVM value")
}
