package com.kingmang.ixion.semantic

import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.api.SourceFile
import com.kingmang.ixion.ast.EnumStatement
import com.kingmang.ixion.ast.ExportStatement
import com.kingmang.ixion.exception.IxException
import com.kingmang.ixion.runtime.PreludeBindings

/** Bootstrap type declarations without recursively importing the prelude or emitting a JVM class. */
internal object PreludeLoader {
    /** Loads and resolves the bundled prelude for the compilation session. */
    fun load(api: IxApi): PreludeBindings {
        val source = checkNotNull(SourceFile.library("prelude")) { "Missing stdlib/prelude.ix" }
        val file = IxFile("", "", "<prelude>", source)
        check(file.statements.all { it is ExportStatement && it.stmt is EnumStatement }) {
            "Only public enum declarations are supported in stdlib/prelude.ix"
        }
        DeclarationCollector(api, listOf(file), null).collect()
        IxException.killIfErrors(api, "Invalid declarations in stdlib/prelude.ix")
        return PreludeBindings(file.exportedTypes)
    }
}
