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

class IxFile @JvmOverloads constructor(
    projectRoot: String,
    relativePath: String,
    name: String?,
    resource: SourceFile? = null
) {
    val sourceFile: SourceFile
    private val diskFile: File?

    /** Disk-backed JVM API. Bundled modules have no local file, use sourceFile for their text. */
    val file: File
        get() = checkNotNull(diskFile) { "${sourceFile.path} is bundled with the compiler. Use sourceFile instead." }

    val isLibrary: Boolean get() = diskFile == null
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
        diskFile = if (resource == null) Path.of(projectRoot, relativePath, this.name + IxionConstant.EXT).toFile() else null
        sourceFile = resource ?: SourceFile.disk(file)
        statements = Parser(LexerImpl(sourceFile.text.reader())).parse()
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
        get() = if (relativePath.isEmpty()) name!! else FilenameUtils.separatorsToUnix(Path.of(relativePath, name).toString())

    override fun toString(): String {
        return sourceFile.name
    }
}
