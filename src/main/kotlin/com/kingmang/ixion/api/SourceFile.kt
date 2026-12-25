package com.kingmang.ixion.api

import java.io.File

/** Parsing and diagnostics use the same text, even for sources inside the compiler JAR. */
class SourceFile(val path: String, val text: String) {
    val name: String get() = path.substringAfterLast('/')

    companion object {
        fun disk(file: File) = SourceFile(file.invariantSeparatorsPath, file.readText())

        fun library(module: String): SourceFile? {
            val path = "stdlib/$module.ix"
            val stream = SourceFile::class.java.getResourceAsStream("/$path") ?: return null
            return SourceFile(path, stream.bufferedReader().use { it.readText() })
        }
    }
}
