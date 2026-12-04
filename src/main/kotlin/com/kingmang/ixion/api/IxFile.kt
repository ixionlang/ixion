package com.kingmang.ixion.api

import com.kingmang.ixion.Visitor
import com.kingmang.ixion.ast.Statement
import com.kingmang.ixion.lexer.LexerImpl
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.runtime.IxType
import org.apache.commons.collections4.map.LinkedMap
import org.apache.commons.io.FilenameUtils
import java.io.File
import java.nio.file.Path
import java.util.function.Function

class IxFile(projectRoot: String, relativePath: String, name: String?) {
    val file: File
    val statements: MutableList<Statement>
    val exports: LinkedMap<String?, IxType?> = LinkedMap<String?, IxType?>()
    val exportedFunctions: MutableMap<String, List<com.kingmang.ixion.runtime.DefType>> = linkedMapOf()
    val exportedTypes: MutableMap<String, IxType> = linkedMapOf()
    val rootContext: Context = Context()
    val projectRoot: String = FilenameUtils.separatorsToUnix(projectRoot)

    val relativePath: String = FilenameUtils.separatorsToUnix(relativePath)

    val name: String? = FilenameUtils.removeExtension(FilenameUtils.removeExtension(name))

    val imports: LinkedMap<String?, IxFile?> = LinkedMap<String?, IxFile?>()

    init {

        val fullPath =
            FilenameUtils.separatorsToUnix(Path.of(projectRoot, relativePath, this.name + IxionConstant.EXT).toString())
        this.file = File(fullPath)

        val lexer = LexerImpl(file)
        val parser = Parser(lexer)
        this.statements = parser.parse()
    }

    fun <R> acceptVisitor(visitor: Visitor<out R>): MutableList<R> {
        val results: MutableList<R> = ArrayList()
        for (s in this.statements) {
            results.add(s.accept(visitor))
        }
        return results
    }

    fun addImport(absolute: String?, ixFile: IxFile?) {
        var absolute = absolute
        absolute = FilenameUtils.separatorsToUnix(absolute)
        imports[absolute] = ixFile
    }

    fun <T : Statement?, R> filter(kind: Class<out T?>, function: Function<in T?, R?>) {
        for (s in statements) {
            if (kind.isInstance(s)) {
                function.apply(kind.cast(s))
            }
        }
    }

    val fullRelativePath: String
        get() = FilenameUtils.separatorsToUnix(Path.of(relativePath, name).toString())

    override fun toString(): String {
        return file.getName()
    }
}
