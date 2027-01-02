import com.kingmang.ixion.Ixion
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Runs Ixion fixtures and compares their output or expected compiler diagnostics. */
class ExamplesTest {

    /** Compares a list literal with a new list built by appending to an empty one. */
    @Test
    fun simple_list() {
        ixAssert("simple_list.ix", """
            [1, 2, 3]
            [20]
        """)
    }

    /** Checks the printed representation of nested structures. */
    @Test
    fun struct() {
        ixAssert("struct.ix", """
            value[left=left_value[arg=first], right=right_value[arg=second]]
        """)
    }

    /** Checks branch selection for integer and floating-point union values. */
    @Test
    fun adt() {
        ixAssert("adt.ix", """
            value 10 is integer
            value 10.0 is float
        """)
    }

    /** Verifies the return value of the floating-point case branch. */
    @Test
    fun case() {
        ixAssert("case_test.ix", """
            30
        """)
    }

    /** Checks numeric and text results from lambda calls. */
    @Test
    fun lambda() {
        ixAssert("lambda.ix", """
            42
            Hello, Ixion
            49
        """)
    }

    /** Compares each intermediate result after arithmetic and boolean updates. */
    @Test
    fun compound_assignment() {
        ixAssert("compound_assignment.ix", """
            15
            12
            24
            6
            2
            true
        """)
    }

    /** Checks form encoding through a module-qualified HTTP call. */
    @Test
    fun module_qualifier() {
        ixAssert("module_qualifier.ix", """
            a+b%26c
        """)
    }

    /** Verifies case conversion and string equality. */
    @Test
    fun strings_module() {
        ixAssert("strings_test.ix", """
            HELLO WORLD
            hello world
            Hello World
            Hello World
            equal
            not equal
        """)
    }

    /** Requires angle brackets around a module path. */
    @Test
    fun specification_use_requires_angle_brackets() {
        ixAssertError("specification_use_invalid.ix", "Expected '<' at the start of using path")
    }

    /** Rejects a public modifier applied to a case expression. */
    @Test
    fun specification_pub_only_wraps_exportable_statements() {
        ixAssertError("specification_pub_invalid.ix", "Expected a type, binding or function declaration after pub.")
    }

    /** Requires a binding name after the type in a case pattern. */
    @Test
    fun specification_case_requires_binding_name() {
        ixAssertError("specification_case_invalid.ix", "A type pattern needs a binding before `=>`.")
    }

    /** Checks that a list of names is printed in order. */
    @Test
    fun string_iteration() {
        ixAssert("string_iteration.ix", """
            Alice
            Bob
            Charlie
        """)
    }

    /** Checks scalar output from explicitly typed bindings. */
    @Test
    fun typed_variable() {
        ixAssert("typed_variable.ix", """
            42
            hello
            3.14
            3.14
            3.14
        """)
    }

    /** Accepts an integer initializer for a union containing integers. */
    @Test
    fun typed_union_variable() {
        ixAssert("typed_union_variable.ix", """
            5
        """)
    }

    /** Rejects a string assigned to an integer binding. */
    @Test
    fun typed_variable_mismatch() {
        ixAssertError("typed_variable_mismatch.ix", "Error")
    }

    /** Compares output from double literals with and without explicit suffixes. */
    @Test
    fun double_test() {
        ixAssert("double_test.ix", """
            3.140000104904175
            3.14
        """)
    }

    /** Compiles a fixture and compares normalized program output. */
    private fun ixAssert(runPath: String, expected: String) {
        val ixion = Ixion()
        assertDoesNotThrow {
            val actual = ixion.getCompiledProgramOutput("/src/test/ixion/$runPath")
            assertEquals(
                normalizeString(expected),
                normalizeString(actual),
                "Строки не совпадают после нормализации"
            )
        }
    }

    /** Checks that the fixture produces the expected compiler error. */
    private fun ixAssertError(runPath: String, expectedMessage: String) {
        val ixion = Ixion()
        val actual = ixion.getCompiledProgramOutput("/src/test/ixion/$runPath")
        assertTrue(actual.startsWith("Error: "), "Expected compilation to fail, got: $actual")
        assertTrue(actual.contains(expectedMessage), "Expected error message to contain: $expectedMessage, got: $actual")
    }

    /** Normalizes text for output comparison. */
    private fun normalizeString(str: String?): String {
        if (str == null) return ""
        val normalized = str
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        val lines = normalized.split('\n')
        val result = StringBuilder()

        for ((index, line) in lines.withIndex()) {
            val trimmed = line.trim()
            if (index == lines.lastIndex && trimmed.isEmpty()) {
                continue
            }
            result.append(trimmed)
            if (index < lines.lastIndex) {
                result.append('\n')
            }
        }

        return result.toString().trim()
    }
}
