package com.kingmang.ixion.exception

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.SourceFile
import com.kingmang.ixion.parser.Node
import java.io.File
import java.text.MessageFormat

/** Formats a numbered compiler diagnostic with source context and an optional suggestion. */
abstract class IxException protected constructor(
    val code: Int,
    private val templateString: String,
    private val suggestion: String?
) {
    /** Reads a disk source and reports the diagnostic at [node]. */
    fun send(ixApi: IxApi, file: File, node: Node, vararg varargs: String?) =
        send(ixApi, SourceFile.disk(file), node, *varargs)

    /** Formats the message and records its location in the compilation session. */
    fun send(ixApi: IxApi, file: SourceFile, node: Node, vararg varargs: String?) {
        val pos = node.position!!
        val start = (pos.line - 2).coerceAtLeast(0)
        val padding = (start + 3).toString().length + 1
        val result = file.text.lineSequence().drop(start).take(3).mapIndexed { index, text ->
            val number = start + index + 1
            val label = "$number:".padStart(padding)
            val marker = if (number == pos.line) "\n$RED_START${"^".repeat(pos.col + padding)}$RESET" else ""
            "$BLUE_START$label$RESET $text$marker"
        }.joinToString("\n")

        val buffer = StringBuilder()
        buffer.append(RED_START)
            .append("[")
            .append(javaClass.getSimpleName())
            .append("] in ")
            .append("${file.name}[${pos.line}:${pos.col}]\n")
            .append(RESET)
            .append(MessageFormat.format(templateString, *varargs)).append("\n")
            .append(result).append("\n")
        if (suggestion != null) {
            buffer.append(suggestion)
        }

        if (ixApi.developmentMode) {
            val caller = Throwable().stackTrace[1]
            buffer.append("\nReported by ").append(caller).append('\n')
        }

        ixApi.errorData!!.add(Data(code, buffer.toString(), pos.line, pos.col))
    }

    /** Diagnostic code, rendered text and source coordinates for API callers. */
    @JvmRecord
    data class Data(val code: Int, val message: String?, val line: Int, val col: Int)

    /** Compilation failure carrying the accumulated diagnostics. */
    class CompilerError(errorMessage: String?, val errorData: MutableList<Data?>?) : Exception(errorMessage)
    companion object {
        /** ANSI prefix for highlighting an error. */
        private const val RED_START = "\u001B[31m"

        /** ANSI prefix for source line numbers. */
        private const val BLUE_START = "\u001B[34m"

        /** Restores terminal colors after highlighting. */
        private const val RESET = "\u001B[0m"

        /** Throws [CompilerError] when the compilation session contains diagnostics. */
        @Throws(CompilerError::class)
        fun killIfErrors(ixApi: IxApi, message: String?) {
            val errors = ixApi.errorData
            if (errors.isNullOrEmpty()) return
            for (error in errors.filterNotNull()) println(error.message)
            throw CompilerError(message, errors)
        }
    }
}
