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

/** Holds a parsed module, its lexical scope and the symbols shared with other modules. */
class IxFile @JvmOverloads constructor(
    projectRoot: String,
    relativePath: String,
    name: String?,
    resource: SourceFile? = null
) {
    /** Source snapshot used for parsing and diagnostics. */
    val sourceFile: SourceFile

    /** Backing file for a project module, absent for bundled sources. */
    private val diskFile: File?

    /** Disk-backed JVM API. Bundled modules have no local file, use sourceFile for their text. */
    val file: File
        get() = checkNotNull(diskFile) { "${sourceFile.path} is bundled with the compiler. Use sourceFile instead." }

    /** Whether this module came from a bundled resource. */
    val isLibrary: Boolean get() = diskFile == null

    /** Top-level syntax nodes in source order. */
    val statements: MutableList<Statement>

    /** Public names and their associated types. */
    val exports: LinkedMap<String?, Type?> = LinkedMap<String?, Type?>()

    /** Public overload sets keyed by exported name. */
    val exportedFunctions: MutableMap<String, List<DefType>> = linkedMapOf()

    /** Public declarations in the type namespace. */
    val exportedTypes: MutableMap<String, Type> = linkedMapOf()

    /** Scope shared by the module's top-level declarations. */
    val rootContext: Context = Context()

    /** Project directory with normalized separators. */
    val projectRoot: String = FilenameUtils.separatorsToUnix(projectRoot)

    /** Module directory relative to the project root. */
    val relativePath: String = FilenameUtils.separatorsToUnix(relativePath)

    /** Module name without the source extension. */
    val name: String? = FilenameUtils.removeExtension(FilenameUtils.removeExtension(name))

    /** Resolved module dependencies indexed by normalized path. */
    val imports: LinkedMap<String?, IxFile?> = LinkedMap<String?, IxFile?>()

    init {
        diskFile = if (resource == null) Path.of(projectRoot, relativePath, this.name + IxionConstant.EXT).toFile() else null
        sourceFile = resource ?: SourceFile.disk(file)
        statements = Parser(LexerImpl(sourceFile.text.reader())).parse()
    }

    /** Visits top-level statements in order and returns one result per statement. */
    fun <R> acceptVisitor(visitor: Visitor<out R>): MutableList<R> {
        return statements.mapTo(mutableListOf()) { it.accept(visitor) }
    }

    /** Associates the normalized import path with its resolved module. */
    fun addImport(absolute: String?, ixFile: IxFile?) {
        imports[FilenameUtils.separatorsToUnix(absolute)] = ixFile
    }

    /** Module path relative to the project root without the source extension. */
    val fullRelativePath: String
        get() = if (relativePath.isEmpty()) name!! else FilenameUtils.separatorsToUnix(Path.of(relativePath, name).toString())

    /** Returns the source file name used in diagnostics. */
    override fun toString(): String {
        return sourceFile.name
    }
}
