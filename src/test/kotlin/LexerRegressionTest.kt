import com.kingmang.ixion.CombinedOutputCapture
import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.exception.IxException.CompilerError
import java.io.File
import java.net.URLClassLoader
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

/** Runs programs covering indexing, loops and literal decoding used by the lexer example. */
class LexerRegressionTest {
    /** Checks string and list indexing. */
    @Test
    fun string_and_list_indexing() {
        assertOutput("lexer_string_index_bug.ix", "a\nc\ny\n20\n3\na\n1\n[]")
    }

    /** Checks struct fields and nested receivers. */
    @Test
    fun struct_fields_and_nested_receivers() {
        assertOutput("lexer_struct_field_bug.ix", "OK\n2\n2")
    }

    /** Checks postfix values and loop stack balance. */
    @Test
    @Tag("legacy-expression-assignment")
    fun postfix_values_and_loop_stack_balance() {
        assertOutput("lexer_postfix_loop_bug.ix", "2\n2\n0\n2.0\n2.0\n1.0\n7")
    }

    /** Checks repeated nested and temporary iterables. */
    @Test
    fun repeated_nested_and_temporary_iterables() {
        assertOutput("lexer_list_iteration_bug.ix", "a\na\naa\nab\nba\nbb\na\nb\n0\n1\n2\n3")
    }

    /** Rejects a boolean used as a string index. */
    @Test
    fun index_must_be_an_integer() {
        assertCompileError("lexer_index_type_invalid.ix", "Expected an argument of type `int`, received `BOOLEAN`.")
    }

    /** Rejects an integer used as an indexing receiver. */
    @Test
    fun target_must_support_indexing() {
        assertCompileError("lexer_index_target_invalid.ix", "Operator `[]` does not support operands")
    }

    /** Compares the lexer demonstration's token output with the expected sequence. */
    @Test
    fun lexer_demo() {
        val actual = runProgram("src/test/ixion/lexer.ix")
        assertEquals("""
            Token[typo=2, name=let, start=0, end=3]
            Token[typo=1, name=x, start=4, end=5]
            Token[typo=6, name==, start=6, end=7]
            Token[typo=3, name=42, start=8, end=10]
            Token[typo=6, name=+, start=11, end=12]
            Token[typo=4, name=3.5, start=13, end=16]
            Token[typo=1, name=x, start=23, end=24]
            Token[typo=6, name=>=, start=25, end=27]
            Token[typo=3, name=2, start=28, end=29]
            Token[typo=9, name=, start=29, end=29]
        """.trimIndent(), actual)
    }

    /** Checks comparison boundaries used by lexer EOF checks. */
    @Test
    fun comparison_boundaries_used_by_lexer_eof_checks() {
        assertOutput("lexer_comparison_boundaries.ix", "false\ntrue\nfalse\ntrue\ntrue\ntrue\nfalse\nfalse\nfalse\ntrue")
    }

    /** Checks decoded string quotes are not removed again. */
    @Test
    fun decoded_string_quotes_are_not_removed_again() {
        assertOutput("lexer_quote_literal.ix", "\"a\"\n\"")
    }

    /** Checks captured program output against the expected lines. */
    private fun assertOutput(file: String, expected: String) {
        assertEquals(expected, runProgram("src/test/ixion/$file"))
    }

    /** Runs the compiled fixture and returns its captured output. */
    private fun runProgram(path: String): String {
        val name = IxApi().compile(System.getProperty("user.dir"), path)
        URLClassLoader(arrayOf(File(".out").toURI().toURL()), javaClass.classLoader).use { loader ->
            CombinedOutputCapture().use { capture ->
                // Invoke directly so verification errors and runtime exceptions fail the test.
                loader.loadClass(name).getMethod("main", Array<String>::class.java)
                    .invoke(null, emptyArray<String>() as Any)
                return capture.output!!.replace("\r\n", "\n").trim()
            }
        }
    }

    /** Verifies that the invalid fixture fails during compilation. */
    private fun assertCompileError(file: String, message: String) {
        CombinedOutputCapture().use { capture ->
            assertThrows(CompilerError::class.java) {
                IxApi().compile(System.getProperty("user.dir"), "src/test/ixion/$file")
            }
            assertTrue(capture.output!!.contains(message), capture.output)
        }
    }
}
