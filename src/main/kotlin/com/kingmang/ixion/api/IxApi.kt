package com.kingmang.ixion.api

import com.kingmang.ixion.api.Debugger.debug
import com.kingmang.ixion.ast.UseStatement
import com.kingmang.ixion.codegen.BytecodeGenerator
import com.kingmang.ixion.codegen.JavaCodegenVisitor
import com.kingmang.ixion.semantic.PreludeLoader
import com.kingmang.ixion.semantic.SemanticVisitor
import com.kingmang.ixion.semantic.DeclarationCollector
import com.kingmang.ixion.exception.IxException
import com.kingmang.ixion.exception.IxException.CompilerError
import com.kingmang.ixion.exception.ModuleNotFoundException
import com.kingmang.ixion.modules.Modules
import com.kingmang.ixion.optimizer.ConstantFoldingVisitor
import com.kingmang.ixion.optimizer.BooleanAlgebraVisitor
import com.kingmang.ixion.runtime.IxionExitException
import com.kingmang.ixion.typechecker.TypeCheckVisitor
import org.apache.commons.io.FilenameUtils
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.FileWriter
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Path
import java.util.*


@JvmRecord
data class IxApi(
    val errorData: MutableList<IxException.Data?>?,
    val compilationSet: MutableMap<String?, IxFile>?,
    val developmentMode: Boolean
) {
    /**
     * Default constructor for IxApi
     */
    constructor() : this(ArrayList<IxException.Data?>(), HashMap(), true)

    /**
     * Compiles Ixion code to JVM bytecode
     * @param projectRoot The root directory of the project
     * @param filename The filename to compile
     * @return The full name of the generated class
     * @throws FileNotFoundException If the file is not found
     * @throws IxException.CompilerError If compilation errors occur
     */
    @Throws(FileNotFoundException::class, CompilerError::class)
    fun compile(projectRoot: String, filename: String?, optimize: Boolean = false): String {
        val relativePath = FilenameUtils.getPath(filename)
        val name = FilenameUtils.getName(filename)

        val entry = parse(projectRoot, relativePath, name)
        IxException.killIfErrors(this, "Correct parser errors before continuing.")

        analyze(optimize)

        output(compilationSet!!)

        val base = entry.fullRelativePath

        return base.replace("/", ".")
    }

    /** Shared semantic pipeline for JVM bytecode, Java source and diagnostics. */
    fun analyze(optimize: Boolean = false) {
        val sources = compilationSet!!.values.toList()
        val prelude = PreludeLoader.load(this)
        val declarations = DeclarationCollector(this, sources, prelude)
        declarations.collect()
        IxException.killIfErrors(this, "Correct declaration errors before checking bodies.")
        for (source in sources) {
            source.acceptVisitor(SemanticVisitor(this, source.rootContext, source))
        }
        IxException.killIfErrors(this, "Correct semantic errors before type checking.")
        declarations.bindExports()
        declarations.validatePublicSignatures()
        IxException.killIfErrors(this, "Correct exported signature errors before type checking.")
        for (source in sources) {
            val checker = TypeCheckVisitor(this, source.rootContext, source, prelude)
            source.statements.forEach {
                checker.visit(it)
            }
        }
        IxException.killIfErrors(this, "Correct type errors before compilation can complete.")
        if (optimize) {
            sources.forEach {
                ConstantFoldingVisitor().optimize(it)
            }
            sources.forEach {
                BooleanAlgebraVisitor().optimize(it)
            }
        }
    }

    // Check the complete set before writing anything, including for direct output()/outputJava() callers.
    private fun validateOutputNames(sources: Collection<IxFile>) {
        for (source in sources) {
            if (source.isLibrary) continue
            val base = FilenameUtils.removeExtension(source.fullRelativePath)
            val root = Path.of(source.projectRoot, IxionConstant.OUT_DIR).toAbsolutePath().normalize()
            val output = Path.of(root.toString(), base).normalize()
            val namespace = root.relativize(output).firstOrNull()?.toString()
            if (namespace.equals(LIBRARY_PACKAGE, ignoreCase = true)) {
                throw CompilerError(
                    "Cannot compile ${source.sourceFile.path}: $LIBRARY_PACKAGE is reserved for bundled modules",
                    errorData
                )
            }
        }
    }

    /**
     * Outputs compiled bytecode to class files
     * @param compilationSet The set of files to output
     * @throws IxException.CompilerError If output errors occur
     */

    @Throws(CompilerError::class)
    fun output(compilationSet: MutableMap<String?, out IxFile>) {
        validateOutputNames(compilationSet.values)
        val bytecodeGenerator = BytecodeGenerator()
        for (key in compilationSet.keys) {
            val source: IxFile = compilationSet[key]!!
            val allByteUnits = bytecodeGenerator.generate(this, source)
            IxException.killIfErrors(this, "Correct build errors before compilation can complete.")

            val byteUnit = allByteUnits.first.toByteArray()
            val base = FilenameUtils.removeExtension(source.fullRelativePath)
            var fileName = Path.of(source.projectRoot, IxionConstant.OUT_DIR, "$base.class").toString()
            var tmp = File(fileName)
            tmp.getParentFile().mkdirs()
            var output: OutputStream?
            try {
                output = FileOutputStream(fileName)
                output.write(byteUnit)
                output.close()
            } catch (_: IOException) {
                exit("The above call to mkdirs() should have worked.", 9)
            }

            for (p in allByteUnits.second.entries) {
                val type = p.key
                val writer = p.value

                val innerName = source.fullRelativePath + "$" + type.name

                fileName = Path.of(source.projectRoot, IxionConstant.OUT_DIR, "$innerName.class").toString()
                tmp = File(fileName)
                tmp.getParentFile().mkdirs()
                try {
                    output = FileOutputStream(fileName)
                    output.write(writer.toByteArray())
                    output.close()
                } catch (_: IOException) {
                    exit("The above call to mkdirs() should have worked.", 9)
                }
            }
        }
    }



    /**
     * Compiles Ixion code to Java source code
     * @param projectRoot The root directory of the project
     * @param filename The filename to compile
     * @return The full name of the generated Java class
     * @throws FileNotFoundException If the file is not found
     * @throws IxException.CompilerError If compilation errors occur
     */
    @Throws(FileNotFoundException::class, CompilerError::class)
    fun compileToJava(projectRoot: String, filename: String?, optimize: Boolean = false): String {
        val relativePath = FilenameUtils.getPath(filename)
        val name = FilenameUtils.getName(filename)

        val entry = parse(projectRoot, relativePath, name)
        IxException.killIfErrors(this, "Correct parser errors before continuing.")

        analyze(optimize)

        outputJava(compilationSet!!)

        val base = entry.fullRelativePath
        return base.replace("/", ".")
    }

    /**
     * Outputs compiled code to Java source files
     * @param compilationSet The set of files to output
     * @throws IxException.CompilerError If output errors occur
     */
    @Throws(CompilerError::class)
    fun outputJava(compilationSet: MutableMap<String?, out IxFile>) {
        validateOutputNames(compilationSet.values)
        for (key in compilationSet.keys) {
            val source: IxFile = compilationSet[key]!!

            val javaGenerator = JavaCodegenVisitor(this, source)
            source.acceptVisitor(javaGenerator)

            val javaCode = javaGenerator.generatedCode
            val base = FilenameUtils.removeExtension(source.fullRelativePath)
            val packageName = if (base.contains("/"))
                base.substring(0, base.lastIndexOf("/")).replace("/", ".")
            else
                ""

            val fullJavaFile = StringBuilder()

            if (!packageName.isEmpty()) {
                fullJavaFile.append("package ").append(packageName).append(";\n\n")
            }

            fullJavaFile.append("import java.util.*;\n")
            fullJavaFile.append("import java.lang.*;\n\n")

            val className = if (base.contains("/"))
                base.substring(base.lastIndexOf("/") + 1)
            else
                base
            fullJavaFile.append("public class ").append(className).append(" {\n")
            fullJavaFile.append(javaCode)
            fullJavaFile.append("}\n")

            val fileName = Path.of(source.projectRoot, IxionConstant.OUT_DIR, "$base.java").toString()
            val javaFile = File(fileName)
            javaFile.getParentFile().mkdirs()

            try {
                FileWriter(javaFile).use { writer ->
                    writer.write(fullJavaFile.toString())
                }
            } catch (e: IOException) {
                exit("Error writing Java file: " + e.message, 9)
            }

            generateStructJavaFiles(source, javaGenerator.structClasses)
        }
    }

    /**
     * Compiles Ixion code to Go source code.
     * The backend intentionally supports a smaller, explicit subset of the language
     * and fails fast on constructs that cannot be represented safely.
     */
    @Throws(FileNotFoundException::class, CompilerError::class)
    fun compileToGo(projectRoot: String, filename: String?, optimize: Boolean = false): String {
        val relativePath = FilenameUtils.getPath(filename)
        val name = FilenameUtils.getName(filename)

        val entry = parse(projectRoot, relativePath, name)
        IxException.killIfErrors(this, "Correct parser errors before continuing.")

        analyze(optimize)
        val base = entry.fullRelativePath
        return base.replace("/", ".")
    }

    /**
     * Generates separate Java files for structures
     * @param source The source file containing structures
     * @param structClasses Map of structure names to their generated code
     */
    private fun generateStructJavaFiles(source: IxFile, structClasses: MutableMap<String?, String?>) {
        val basePackage = if (source.fullRelativePath.contains("/"))
            source.fullRelativePath.substring(0, source.fullRelativePath.lastIndexOf("/")).replace("/", ".")
        else
            ""

        for (entry in structClasses.entries) {
            val structName = entry.key
            val structCode = entry.value

            val fullStructFile = StringBuilder()

            if (!basePackage.isEmpty()) {
                fullStructFile.append("package ").append(basePackage).append(";\n\n")
            }

            fullStructFile.append("public class ").append(structName).append(" {\n")
            fullStructFile.append(structCode)
            fullStructFile.append("}\n")

            val fileName = Path.of(
                source.projectRoot, IxionConstant.OUT_DIR,
                basePackage.replace(".", "/"), "$structName.java"
            ).toString()
            val structFile = File(fileName)
            structFile.getParentFile().mkdirs()

            try {
                FileWriter(structFile).use { writer ->
                    writer.write(fullStructFile.toString())
                }
            } catch (e: IOException) {
                exit("Error writing struct Java file: " + e.message, 9)
            }
        }
    }

    /**
     * Universal compilation method with target selection
     * @param projectRoot The root directory of the project
     * @param filename The filename to compile
     * @param target The compilation target (JVM bytecode or Java source)
     * @return The full name of the generated class
     * @throws FileNotFoundException If the file is not found
     * @throws IxException.CompilerError If compilation errors occur
     */
    @Throws(FileNotFoundException::class, CompilerError::class)
    fun compile(projectRoot: String, filename: String?, target: CompilationTarget): String {
        return when (target) {
            CompilationTarget.JVM_BYTECODE -> compile(projectRoot, filename)
            CompilationTarget.JAVA_SOURCE -> compileToJava(projectRoot, filename)
            CompilationTarget.GO_SOURCE -> compileToGo(projectRoot, filename)
        }
    }

    /**
     * Enum representing compilation targets
     */
    enum class CompilationTarget {
        JVM_BYTECODE,
        JAVA_SOURCE,
        GO_SOURCE
    }

    /**
     * Parses an Ixion file and its imports
     * @param projectRoot The root directory of the project
     * @param relativePath The relative path of the file
     * @param name The name of the file
     * @return The parsed IxFile object
     * @throws FileNotFoundException If the file is not found
     */
    @Throws(FileNotFoundException::class)
    fun parse(projectRoot: String, relativePath: String, name: String?): IxFile {
        val root = Path.of(projectRoot).toAbsolutePath().normalize()
        val source = IxFile(projectRoot, relativePath, name)
        val key = source.file.absoluteFile.normalize().invariantSeparatorsPath
        parseImports(root, key, source)
        return source
    }

    private fun parseImports(root: Path, key: String, source: IxFile) {
        // Register before descending so a cycle cannot parse the same module twice.
        compilationSet!![key] = source
        debug("Parsing `${source.sourceFile.path}`")
        for (statement in source.statements.filterIsInstance<UseStatement>()) {
            val module = statement.stringLiteral.source
            val local = if (source.isLibrary) null else projectModule(root, source, module)
            when {
                local != null -> {
                    val id = local.toFile().invariantSeparatorsPath
                    val imported = compilationSet[id] ?: parse(
                        source.projectRoot, root.relativize(local.parent).toString(), local.fileName.toString()
                    )
                    source.addImport(id, imported)
                }
                module in Modules.modules -> continue // Native signatures are bound in DeclarationCollector.
                else -> {
                    val id = "stdlib:$module"
                    val imported = compilationSet[id] ?: libraryModule(root, source, id, module)
                    if (imported != null) source.addImport(id, imported)
                    else ModuleNotFoundException().send(this, source.sourceFile, statement, module)
                }
            }
        }
    }

    private fun projectModule(root: Path, source: IxFile, module: String): Path? {
        val rooted = root.resolve("$module.ix")
        if (rooted.toFile().isFile) return rooted
        val sibling = root.resolve(source.relativePath).resolve("$module.ix").normalize()
        return sibling.takeIf { it.toFile().isFile }
    }

    private fun libraryModule(root: Path, source: IxFile, id: String, module: String): IxFile? {
        if (module == "prelude") return null // Only PreludeLoader can introduce these declarations.
        val resource = SourceFile.library(module) ?: return null
        // '$' is legal on the JVM but cannot appear in Ixion import paths.
        val directory = "$LIBRARY_PACKAGE/" + FilenameUtils.getPath(module)
        val imported = IxFile(source.projectRoot, directory, FilenameUtils.getName(module), resource)
        parseImports(root, id, imported)
        return imported
    }

    companion object {
        private const val LIBRARY_PACKAGE = "\$stdlib"

        /**
         * Extracts class name from IxFile
         * @param file The IxFile object
         * @return The class name
         */
        @JvmStatic
        fun getClassName(file: IxFile): String {
            var fileName = file.fullRelativePath
            val lastSlash = fileName.lastIndexOf('/')
            if (lastSlash != -1) {
                fileName = fileName.substring(lastSlash + 1)
            }
            val dotIndex = fileName.lastIndexOf('.')
            if (dotIndex != -1) {
                fileName = fileName.substring(0, dotIndex)
            }
            return fileName
        }

        /**
         * Exits the application with an error message and code
         * @param message The error message to display
         * @param code The exit code
         */
        @JvmStatic
        fun exit(message: String?, code: Int): Nothing {
            throw IxionExitException(message, code)
        }

        /**
         * Exits the application with a throwable cause and code
         * @param cause The cause
         * @param code The exit code
         */
        @JvmStatic
        fun exit(cause: Throwable?, code: Int): Nothing {
            throw IxionExitException(cause, code)
        }
    }
}
