import com.kingmang.ixion.Ixion
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class ExamplesTest {

    @Test
    fun simple_list() {
        ixAssert("simple_list.ix", """
            [1, 2, 3]
            [20]
        """)
    }

    @Test
    fun struct() {
        ixAssert("struct.ix", """
            value[left=left_value[arg=first], right=right_value[arg=second]]
        """)
    }

    @Test
    fun adt() {
        ixAssert("adt.ix", """
            value 10 is integer
            value 10.0 is float
        """)
    }

    @Test
    fun case() {
        ixAssert("case_test.ix", """
            30
        """)
    }

    @Test
    fun lambda() {
        ixAssert("lambda.ix", """
            42
            Hello, Ixion
            49
        """)
    }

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

    @Test
    fun module_qualifier() {
        ixAssert("module_qualifier.ix", """
            a+b%26c
        """)
    }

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

    @Test
    fun specification_use_requires_angle_brackets() {
        ixAssertError("specification_use_invalid.ix", "Expected '<' at the start of using path")
    }

    @Test
    fun specification_pub_only_wraps_exportable_statements() {
        ixAssertError("specification_pub_invalid.ix", "Can only export struct, type alias, variable, enum or function.")
    }

    @Test
    fun specification_case_requires_binding_name() {
        ixAssertError("specification_case_invalid.ix", "Expected name for reified value before `=>` in case statement.")
    }

    @Test
    fun string_iteration() {
        ixAssert("string_iteration.ix", """
            Alice
            Bob
            Charlie
        """)
    }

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

    @Test
    fun typed_union_variable() {
        ixAssert("typed_union_variable.ix", """
            5
        """)
    }

    @Test
    fun typed_variable_mismatch() {
        ixAssertError("typed_variable_mismatch.ix", "Error")
    }

    @Test
    fun double_test() {
        ixAssert("double_test.ix", """
            3.140000104904175
            3.14
        """)
    }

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

    private fun ixAssertError(runPath: String, expectedMessage: String) {
        val ixion = Ixion()
        val actual = ixion.getCompiledProgramOutput("/src/test/ixion/$runPath")
        assertTrue(actual.startsWith("Error: "), "Expected compilation to fail, got: $actual")
        assertTrue(actual.contains(expectedMessage), "Expected error message to contain: $expectedMessage, got: $actual")
    }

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
