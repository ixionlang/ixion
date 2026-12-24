package com.kingmang.ixion.exception

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.SourceFile
import com.kingmang.ixion.parser.Node
import java.io.File
import java.text.MessageFormat
import java.util.function.Consumer

abstract class IxException protected constructor(
    val code: Int,
    private val templateString: String,
    private val suggestion: String?
) {
    fun send(ixApi: IxApi, file: File, node: Node, vararg varargs: String?) =
        send(ixApi, SourceFile.disk(file), node, *varargs)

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
            val stackTrace = Thread.currentThread().stackTrace[2]
            val sourceLineNumber = stackTrace.lineNumber
            val sourceLocation = "${stackTrace.className}:${stackTrace.methodName}"
            val logSource = "\nLogged from $sourceLocation@$sourceLineNumber\n"
            buffer.append(logSource)
        }

        ixApi.errorData!!.add(Data(code, buffer.toString(), pos.line, pos.col))
    }

    @JvmRecord
    data class Data(val code: Int, val message: String?, val line: Int, val col: Int)

    class CompilerError(errorMessage: String?, val errorData: MutableList<Data?>?) : Exception(errorMessage)
    companion object {
        private const val RED_START = "\u001B[31m"
        private const val BLUE_START = "\u001B[34m"
        private const val RESET = "\u001B[0m"

        @Throws(CompilerError::class)
        fun killIfErrors(ixApi: IxApi, message: String?) {
            if (!ixApi.errorData!!.isEmpty()) {
                ixApi.errorData.forEach(Consumer { e: Data? ->
                    println(e!!.message)
                })
                throw CompilerError(message, ixApi.errorData)
            }
        }
    }
}
