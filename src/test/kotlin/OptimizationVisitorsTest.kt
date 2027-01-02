import com.kingmang.ixion.api.Context
import com.kingmang.ixion.ast.*
import com.kingmang.ixion.lexer.Position
import com.kingmang.ixion.lexer.Token
import com.kingmang.ixion.lexer.TokenType
import com.kingmang.ixion.optimizer.BooleanAlgebraVisitor
import com.kingmang.ixion.optimizer.ConstantFoldingVisitor
import com.kingmang.ixion.runtime.DefType
import com.kingmang.ixion.types.PrimitiveType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Checks constant folding at numeric and character boundaries. */
class OptimizationVisitorsTest {
    /** Shared location for synthetic syntax nodes. */
    private val position = Position(3, 7)

    /** Builds a checked boolean variable at a known source position. */
    private fun variable(name: String): Expression =
        IdentifierExpression(position, Token(TokenType.IDENTIFIER, 3, 7, name))
            .also { it.realType = PrimitiveType.BOOLEAN }

    /** Builds a checked binary expression for isolation and traversal tests. */
    private fun binary(left: Expression, operator: TokenType, right: Expression): Expression =
        BinaryExpression(position, left, Token(operator, 3, 7, operator.name), right)
            .also { it.realType = left.realType }

    /** Creates a typed literal independently of the parser and semantic pipeline. */
    private fun literal(type: TokenType, source: String, checkedType: PrimitiveType): Expression =
        LiteralExpression(position, Token(type, 3, 7, source)).also { it.realType = checkedType }

    /** Checks signed 32-bit overflow during constant folding. */
    @Test fun integer_folding_wraps_at_signed_32_bit_boundaries() {
        fun int(value: Int) = literal(TokenType.INT, value.toString(), PrimitiveType.INT)
        fun assertFold(left: Int, op: TokenType, right: Int, expected: Int) {
            val input = binary(int(left), op, int(right))
            val result = ConstantFoldingVisitor().rewriteExpression(input) as LiteralExpression
            assertEquals(expected.toString(), result.literal.source, "$left $op $right")
            assertEquals(TokenType.INT, result.literal.type)
            assertEquals(PrimitiveType.INT, result.realType)
            assertEquals(position, result.position)
        }

        assertFold(Int.MAX_VALUE, TokenType.ADD, 1, Int.MIN_VALUE)
        assertFold(Int.MIN_VALUE, TokenType.SUB, 1, Int.MAX_VALUE)
        assertFold(50_000, TokenType.MUL, 50_000, -1_794_967_296)
        assertFold(Int.MAX_VALUE, TokenType.MUL, Int.MAX_VALUE, 1)
        assertFold(Int.MIN_VALUE, TokenType.DIV, -1, Int.MIN_VALUE)
        assertFold(Int.MIN_VALUE, TokenType.MOD, -1, 0)
        for (op in listOf(TokenType.DIV, TokenType.MOD)) {
            val input = binary(int(1), op, int(0))
            assertTrue(ConstantFoldingVisitor().rewriteExpression(input) is BinaryExpression)
        }
    }

    /** Verifies conversion of character literals to code units before integer addition. */
    @Test fun integer_folding_widens_char_to_its_code_unit_before_addition() {
        val max = literal(TokenType.INT, Int.MAX_VALUE.toString(), PrimitiveType.INT)
        val digit = literal(TokenType.CHAR, "1", PrimitiveType.CHAR)
        for ((left, right) in listOf(max to digit, digit to max)) {
            val input = binary(left, TokenType.ADD, right).also { it.realType = PrimitiveType.INT }
            val result = ConstantFoldingVisitor().rewriteExpression(input) as LiteralExpression
            assertEquals("-2147483600", result.literal.source)
            assertEquals(TokenType.INT, result.literal.type)
            assertEquals(PrimitiveType.INT, result.realType)
        }
    }

    /** Leaves character arithmetic intact even when the characters are digits. */
    @Test fun char_arithmetic_stays_unfolded_even_for_digits() {
        fun char(value: String) = literal(TokenType.CHAR, value, PrimitiveType.CHAR)
        for ((left, right) in listOf("a" to "b", "1" to "2")) {
            val input = binary(char(left), TokenType.ADD, char(right))
            val result = ConstantFoldingVisitor().rewriteExpression(input)
            assertTrue(result is BinaryExpression)
            assertEquals(PrimitiveType.CHAR, result.realType)
        }
    }

    /** Ensures neither pass performs the other's rules and constant folding still handles boolean XOR. */
    @Test fun visitors_apply_independent_optimization_rules() {
        val a = variable("a")
        val cancellation = binary(a, TokenType.XOR, a)
        assertTrue(ConstantFoldingVisitor().rewriteExpression(cancellation) is BinaryExpression)
        val simplified = BooleanAlgebraVisitor().rewriteExpression(cancellation) as LiteralExpression
        assertEquals(Token(TokenType.FALSE, position.line, position.col, "false"), simplified.literal)
        assertEquals(position, simplified.position)

        val sum = binary(literal(TokenType.INT, "2", PrimitiveType.INT), TokenType.ADD,
            literal(TokenType.INT, "3", PrimitiveType.INT))
        assertTrue(BooleanAlgebraVisitor().rewriteExpression(sum) is BinaryExpression)
        val folded = ConstantFoldingVisitor().rewriteExpression(sum) as LiteralExpression
        assertEquals("5", folded.literal.source)
        assertEquals(PrimitiveType.INT, folded.realType)
        assertEquals(position, folded.position)

        val xor = binary(literal(TokenType.TRUE, "true", PrimitiveType.BOOLEAN), TokenType.XOR,
            literal(TokenType.FALSE, "false", PrimitiveType.BOOLEAN))
        assertEquals(TokenType.TRUE,
            (ConstantFoldingVisitor().rewriteExpression(xor) as LiteralExpression).literal.type)
    }

    /** Checks that the boolean pass handles grouping and visits call arguments without changing call metadata. */
    @Test fun boolean_visitor_rewrites_nested_arguments_and_preserves_call_annotations() {
        val a = variable("a")
        val b = variable("b")
        val grouped = GroupingExpression(position, binary(a, TokenType.XOR, b))
            .also { it.realType = PrimitiveType.BOOLEAN }
        val call = CallExpression(position, variable("effect"),
            mutableListOf(binary(grouped, TokenType.XOR, a)))
        call.foreign = Token(TokenType.IDENTIFIER, 3, 7, "foreign")
        call.specialization = mapOf("T" to PrimitiveType.BOOLEAN)
        call.realType = PrimitiveType.BOOLEAN

        val rewritten = BooleanAlgebraVisitor().rewriteExpression(call) as CallExpression
        assertSame(b, rewritten.arguments.single())
        assertSame(call.item, rewritten.item)
        assertSame(call.foreign, rewritten.foreign)
        assertSame(call.specialization, rewritten.specialization)
        assertSame(call.realType, rewritten.realType)
        assertEquals(call.position, rewritten.position)
    }

    /** Verifies both passes retain function signatures, block contexts, and checked match nodes. */
    @Test fun shared_traversal_preserves_checked_metadata_across_passes() {
        val context = Context()
        val a = variable("a")
        val cancellation = binary(a, TokenType.XOR, a)
        val case = CaseExpression(position, cancellation, emptyList()).also { it.realType = PrimitiveType.BOOLEAN }
        val body = BlockStatement(position, mutableListOf(ExpressionStatement(position, case),
            ReturnStatement(position, cancellation), null), context)
        val function = DefStatement(position, Token(TokenType.IDENTIFIER, 3, 7, "test"),
            mutableListOf(), null, body, mutableListOf())
        function.functionType = DefType("test", mutableListOf())

        val folded = ConstantFoldingVisitor().rewriteStatement(function) as DefStatement
        val rewritten = BooleanAlgebraVisitor().rewriteStatement(folded) as DefStatement
        for (result in listOf(folded, rewritten)) {
            assertSame(function.functionType, result.functionType)
            assertSame(context, result.body!!.context)
            assertSame(case, (result.body.statements[0] as ExpressionStatement).expression)
            assertSame(cancellation, case.subject)
            assertNull(result.body.statements[2])
        }
        assertTrue((folded.body!!.statements[1] as ReturnStatement).expression is BinaryExpression)
        assertEquals(TokenType.FALSE,
            ((rewritten.body!!.statements[1] as ReturnStatement).expression as LiteralExpression).literal.type)
    }
}
