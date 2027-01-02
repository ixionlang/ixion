import com.kingmang.ixion.api.IxApi
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File
import java.lang.reflect.Method
import java.net.URLClassLoader

/** Exercises the Ixion lexer example through its compiled JVM entry points. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LexerTokenTest {
    /** Class loader for the compiled lexer example. */
    private lateinit var loader: URLClassLoader

    /** Reflected entry point for scanning one token. */
    private lateinit var nextToken: Method

    /** Compiles the lexer example and loads its generated entry points. */
    @BeforeAll
    fun compileLexer() {
        val name = IxApi().compile(System.getProperty("user.dir"), "src/test/ixion/lexer.ix")
        loader = URLClassLoader(arrayOf(File(".out").toURI().toURL()), javaClass.classLoader)
        nextToken = loader.loadClass(name).getMethod("_next_token", String::class.java, Int::class.javaPrimitiveType)
    }

    /** Releases the generated lexer classes after the suite. */
    @AfterAll
    fun closeLoader() {
        if (::loader.isInitialized) loader.close()
    }

    /** Checks empty input and trivia reach EOF. */
    @Test
    fun empty_input_and_trivia_reach_eof() {
        assertEquals(listOf(Token(9, "", 0, 0)), scan(""))
        assertEquals(listOf(Token(9, "", 4, 4)), scan(" \t\r\n"))
    }

    /** Distinguishes keywords from identifiers and decimal points from adjacent tokens. */
    @Test
    fun keywords_identifiers_and_decimal_boundaries() {
        assertEquals(
            listOf(2 to "let", 2 to "mut", 1 to "variable_1", 2 to "lambda", 1 to "A2", 3 to "0", 3 to "12", 4 to "3.5", 3 to "7", 7 to ".", 9 to ""),
            scan("let mut variable_1 lambda A2 0 12 3.5 7.").map { it.kind to it.text }
        )
    }

    /** Verifies longest-match tokenization of operators with shared prefixes. */
    @Test
    fun operators_use_longest_match() {
        assertEquals(
            listOf(3 to "1", 6 to "..", 3 to "2", 7 to "...", 6 to "==", 6 to "=", 6 to "**", 6 to "*", 6 to "=>", 6 to "::", 6 to ">=", 7 to "(", 7 to ")", 9 to ""),
            scan("1..2 ... == = ** * => :: >= ()").map { it.kind to it.text }
        )
    }

    /** Exercises empty block comments and line comments ending at EOF. */
    @Test
    fun comments_include_empty_blocks_and_eof() {
        val source = "/**/let/* text\nmore */x// end"
        val tokens = scan(source)
        assertEquals(listOf(2 to "let", 1 to "x", 9 to ""), tokens.map { it.kind to it.text })
        assertEquals(4, tokens[0].start)
        assertEquals(source.length, tokens.last().end)
        assertEquals(listOf(Token(9, "", 5, 5)), scan("//end"))
    }

    /** Checks strings decode escapes and preserve source offsets. */
    @Test
    fun strings_decode_escapes_and_preserve_source_offsets() {
        val source = "\"hi\\n\\t\\r\\\"\\\\\""
        assertEquals(listOf(Token(5, "hi\n\t\r\"\\", 0, source.length), Token(9, "", source.length, source.length)), scan(source))
        assertEquals(listOf(Token(5, "", 0, 2), Token(9, "", 2, 2)), scan("\"\""))
    }

    /** Checks malformed input produces error tokens. */
    @Test
    fun malformed_input_produces_error_tokens() {
        for ((source, message) in listOf(
            "/*" to "Unterminated comment",
            "\"abc" to "Unterminated string",
            "\"a\nb\"" to "Newline in string",
            "\"\\q\"" to "Invalid string escape",
            "@" to "Unexpected character: @"
        )) {
            val token = scan(source).last()
            assertEquals(8, token.kind, source)
            assertEquals(message, token.text, source)
            assertEquals(0, token.start, source)
        }
    }

    /** Token data extracted from the compiled example for comparison. */
    private data class Token(val kind: Int, val text: String, val start: Int, val end: Int)

    /** Collects tokens produced by the compiled lexer for the supplied input. */
    private fun scan(source: String): List<Token> {
        val result = mutableListOf<Token>()
        var cursor = 0
        repeat(source.length + 2) {
            val value = nextToken.invoke(null, source, cursor)
            val product = value as com.kingmang.ixion.runtime.IxDataValue
            val token = Token(product.ixField(0) as Int, product.ixField(1) as String,
                product.ixField(2) as Int, product.ixField(3) as Int)
            assertEquals(cursor, token.start)
            assertTrue(token.end in cursor..source.length)
            if (token.kind != 0) result.add(token)
            if (token.kind == 8 || token.kind == 9) return result
            assertTrue(token.end > cursor, "Lexer must advance: $token")
            cursor = token.end
        }
        error("Lexer did not terminate")
    }
}
