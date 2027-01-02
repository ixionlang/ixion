import com.kingmang.ixion.CombinedOutputCapture
import com.kingmang.ixion.api.IxApi
import com.kingmang.ixion.api.SourceFile
import com.kingmang.ixion.ast.IdentifierExpression
import com.kingmang.ixion.exception.*
import com.kingmang.ixion.exception.IxException.CompilerError
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** Verifies diagnostic content and locations for invalid typed expressions. */
class TypeDiagnosticTest {
    /** Isolated directory for test sources and generated files. */
    @TempDir
    lateinit var temporary: Path

    /** Checks the diagnostic code and text for an invalid program. */
    private fun assertDiagnostic(source: String, expected: String) {
        Files.writeString(temporary.resolve("test.ix"), source.trimIndent())
        val api = IxApi()
        api.parse(temporary.toString(), "", "test.ix")
        CombinedOutputCapture().use {
            val failure = assertThrows(CompilerError::class.java) { api.analyze() }
            val messages = failure.errorData!!.filterNotNull().map { it.message.orEmpty() }
            assertTrue(messages.any { expected in it }, messages.toString())
            assertTrue(messages.none { Regex("\\{\\d+}").containsMatchIn(it) }, messages.toString())
        }
    }

    /** Checks binary operator errors include both operand types. */
    @Test
    fun binary_operator_errors_include_both_operand_types() {
        assertDiagnostic("""
            def increment[T](value: T): T {
                return value + 1
            }
        """, "Operator `+` does not support operands `T` and `INT`.")
        assertDiagnostic("def f(value: any) { let result = value + 1 }",
            "Operator `+` does not support operands `ANY` and `INT`.")
        assertDiagnostic("def f() { let result = \"a\" < \"b\" }",
            "Operator `<` does not support operands `STRING` and `STRING`.")
        assertDiagnostic("def f() { let result = true < false }",
            "Operator `<` does not support operands `BOOLEAN` and `BOOLEAN`.")
        assertDiagnostic("def f() { let result = 1 && 2 }",
            "Operator `&&` does not support operands `INT` and `INT`.")
    }

    /** Checks assignment errors include declared and actual types. */
    @Test
    fun assignment_errors_include_declared_and_actual_types() {
        assertDiagnostic("def f() { let mut value = 1 value = \"wrong\" }",
            "Binding `value` expects `INT`, but the assigned value has type `STRING`.")
    }

    /** Checks return errors include declared and actual types. */
    @Test
    fun return_errors_include_declared_and_actual_types() {
        assertDiagnostic("def f(): int { return \"wrong\" }",
            "Function `f` expects `INT`, but this path returns `STRING`.")
        assertDiagnostic("def f(): int {}",
            "Function `f` expects `INT`, but this path returns `unit`.")
    }

    /** Checks diagnostic codes, source coordinates and placeholder substitution. */
    @Test
    fun diagnostic_templates_keep_codes_coordinates_and_placeholders() {
        val diagnostics = listOf(
            1 to BadAssignmentException(),
            2 to CannotApplyOperatorException(),
            3 to CannotPostfixException(),
            4 to ExternNotFoundException(),
            5 to FieldNotPresentException(),
            6 to FunctionSignatureMismatchException(),
            7 to IdentifierNotFoundException(),
            8 to ImplementationException(),
            9 to ListLiteralIncompleteException(),
            10 to ListTypeException(),
            11 to MatchCoverageException(),
            13 to ModuleNotFoundException(),
            15 to NotIterableException(),
            16 to ParameterTypeMismatchException(),
            18 to RedeclarationException(),
            19 to ReservedWordException(),
            20 to ReturnTypeMismatchException(),
            21 to TypeNotResolvedException(),
            23 to VoidUsageException()
        )
        val source = SourceFile("sample.ix", "def main() {\n    x\n}")
        val node = IdentifierExpression(Position(2, 5), Token(TokenType.IDENTIFIER, 2, 5, "x"))
        val api = IxApi()
        for ((code, diagnostic) in diagnostics) {
            diagnostic.send(api, source, node, "name", "expected", "actual")
            val data = requireNotNull(api.errorData!!.last())
            assertEquals(code, data.code)
            assertEquals(2, data.line)
            assertEquals(5, data.col)
            assertFalse(Regex("\\{\\d+}").containsMatchIn(data.message.orEmpty()))
        }
    }
}
