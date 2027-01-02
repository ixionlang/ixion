package com.kingmang.ixion.codegen

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.api.IxionConstant.Clinit
import com.kingmang.ixion.api.IxionConstant.Init
import com.kingmang.ixion.runtime.StructType
import org.apache.commons.io.FilenameUtils
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.commons.GeneratorAdapter
import org.objectweb.asm.commons.Method

/** Builds JVM class files for an analyzed Ixion module. */
class BytecodeGenerator {
    /** Generates the module class and its associated structure classes. */
    fun generate(compiler: IxApi, source: IxFile): Pair<ClassWriter, Map<StructType, ClassWriter>> {
        val writer = ClassWriter(CodegenVisitor.FLAGS)
        val owner = Type.getObjectType(FilenameUtils.removeExtension(source.fullRelativePath))
        writer.visit(
            CodegenVisitor.CLASS_VERSION,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            owner.internalName,
            null,
            "java/lang/Object",
            null
        )
        emitSingleton(writer, owner)
        val visitor = CodegenVisitor(compiler, source.rootContext, source, writer)
        source.acceptVisitor(visitor)
        writer.visitEnd()
        return writer to visitor.getStructWriters()
    }

    /** Emits the shared instance for a singleton value. */
    private fun emitSingleton(writer: ClassWriter, owner: Type) {
        val constructor = Method(Init, "()V")
        GeneratorAdapter(Opcodes.ACC_PUBLIC, constructor, null, null, writer).apply {
            loadThis()
            invokeConstructor(Type.getType(Any::class.java), constructor)
            returnValue()
            endMethod()
        }

        val access = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC
        writer.visitField(access, "instance", owner.descriptor, null, null).visitEnd()
        GeneratorAdapter(Opcodes.ACC_STATIC, Method(Clinit, "()V"), null, null, writer).apply {
            newInstance(owner)
            dup()
            invokeConstructor(owner, constructor)
            putStatic(owner, "instance", owner)
            returnValue()
            endMethod()
        }
    }

    companion object {
        /** Adds a string representation to the generated class. */
        fun addToString(writer: ClassWriter, struct: StructType, owner: Type) {
            val method = Method("toString", "()Ljava/lang/String;")
            val ga = GeneratorAdapter(Opcodes.ACC_PUBLIC, method, null, null, writer)
            val builder = Type.getType(StringBuilder::class.java)
            val append = Method("append", builder, arrayOf(Type.getType(String::class.java)))
            ga.newInstance(builder)
            ga.dup()
            ga.push(struct.name + "[")
            ga.invokeConstructor(builder, Method(Init, "(Ljava/lang/String;)V"))

            struct.parameters.forEachIndexed { index, (name, field) ->
                val type = Type.getType(field.descriptor)
                ga.push((if (index == 0) "" else ", ") + name + "=")
                ga.invokeVirtual(builder, append)
                ga.loadThis()
                ga.getField(owner, name, type)
                val argument = if (type.sort == Type.OBJECT || type.sort == Type.ARRAY) {
                    Type.getType(Any::class.java)
                } else type
                ga.invokeVirtual(builder, Method("append", builder, arrayOf(argument)))
            }
            ga.push("]")
            ga.invokeVirtual(builder, append)
            ga.invokeVirtual(builder, method)
            ga.returnValue()
            ga.endMethod()
        }
    }
}
