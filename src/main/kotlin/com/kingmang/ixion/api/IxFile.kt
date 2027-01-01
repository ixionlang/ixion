package com.kingmang.ixion.api

import com.kingmang.ixion.Visitor
import com.kingmang.ixion.ast.Statement
import com.kingmang.ixion.lexer.LexerImpl
import com.kingmang.ixion.parser.Parser
import com.kingmang.ixion.runtime.DefType
import com.kingmang.ixion.types.Type
import java.io.File
import java.nio.file.Path
import org.apache.commons.collections4.map.LinkedMap
import org.apache.commons.io.FilenameUtils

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
    val exports: LinkedMap<String?, Type?> = LinkedMap<String?, Type?>()
    val exportedFunctions: MutableMap<String, List<DefType>> = linkedMapOf()
    val exportedTypes: MutableMap<String, Type> = linkedMapOf()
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
        return statements.mapTo(mutableListOf()) { it.accept(visitor) }
    }

    fun addImport(absolute: String?, ixFile: IxFile?) {
        imports[FilenameUtils.separatorsToUnix(absolute)] = ixFile
    }

    val fullRelativePath: String
        get() = if (relativePath.isEmpty()) name!! else FilenameUtils.separatorsToUnix(Path.of(relativePath, name).toString())

    override fun toString(): String {
        return sourceFile.name
    }
}
