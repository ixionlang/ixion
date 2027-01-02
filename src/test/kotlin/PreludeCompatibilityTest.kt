import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.IxFile
import com.kingmang.ixion.exception.IxException.CompilerError
import com.kingmang.ixion.modules.Modules
import com.kingmang.ixion.runtime.AdtType
import com.kingmang.ixion.runtime.PreludeTypes
import com.kingmang.ixion.types.PrimitiveType
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Checks JVM compatibility and reserved output names for the bundled prelude. */
class PreludeCompatibilityTest {
    /** Project directory for compatibility checks. */
    @TempDir lateinit var root: Path

    /** Verifies binary compatibility of the original disk-backed JVM entry points. */
    @Test fun disk_api_keeps_the_original_jvm_descriptors() {
        val path = Files.writeString(root.resolve("main.ix"), "use <option> def main() {}")
        val string = String::class.java
        val constructor = IxFile::class.java.getConstructor(string, string, string)
        val entry = constructor.newInstance(root.toString(), "", "main.ix")
        assertEquals(File::class.java, IxFile::class.java.getMethod("getFile").returnType)
        assertEquals(path.toFile(), entry.file)
        assertEquals(Files.readString(path), entry.sourceFile.text)

        val parsed = IxApi().parse(root.toString(), "", "main.ix")
        val bundled = parsed.imports.values.single()!!
        assertTrue(bundled.isLibrary)
        assertEquals("stdlib/option.ix", bundled.sourceFile.path)
        assertTrue(bundled.sourceFile.text.contains("pub def isSome"))
        assertFalse(Files.exists(root.resolve(bundled.sourceFile.path)))
    }

    /** Checks legacy native signatures use the parsed prelude. */
    @Test fun legacy_native_signatures_use_the_parsed_prelude() {
        val get = Modules.getExports("std").filterNotNull().single { it.name == "get" }
        val option = get.returnType as AdtType
        assertSame(PreludeTypes.option, option.declaration)
        assertSame(PreludeTypes.option, PreludeTypes.option(PrimitiveType.INT).declaration)
    }

    /** Checks that both backends reject reserved entry names before writing output. */
    @Test fun both_backends_reject_reserved_entry_before_writing_any_files() {
        val reserved = "\$stdlib"
        Files.createDirectory(root.resolve(reserved))
        Files.writeString(root.resolve("$reserved/option.ix"), "use <helper> def main() { helper::test() }")
        Files.writeString(root.resolve("helper.ix"),
            "use <option> pub def test() { option::isNone(Option[int]::None) }")
        for (entry in listOf("$reserved/option.ix", "./$reserved/option.ix", "$reserved/../$reserved/option.ix")) {
            for (java in listOf(false, true)) {
                val api = IxApi()
                val error = assertThrows(CompilerError::class.java) {
                    if (java) api.compileToJava(root.toString(), entry) else api.compile(root.toString(), entry)
                }
                assertTrue(error.message.orEmpty().contains("$reserved is reserved"), error.message)
                assertFalse(Files.exists(root.resolve(".out")))
            }
        }
    }
}
