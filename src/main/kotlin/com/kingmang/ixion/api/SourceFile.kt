package com.kingmang.ixion.api

import java.io.File

/** Parsing and diagnostics use the same text, even for sources inside the compiler JAR. */
class SourceFile(val path: String, val text: String) {
    /** Last path component used in diagnostic headings. */
    val name: String get() = path.substringAfterLast('/')

    companion object {
        /** Reads a disk file into a source snapshot with normalized path separators. */
        fun disk(file: File) = SourceFile(file.invariantSeparatorsPath, file.readText())

        /** Reads a bundled standard library module, returning null if the resource is absent. */
        fun library(module: String): SourceFile? {
            val path = "stdlib/$module.ix"
            val stream = SourceFile::class.java.getResourceAsStream("/$path") ?: return null
            return SourceFile(path, stream.bufferedReader().use { it.readText() })
        }
    }
}
