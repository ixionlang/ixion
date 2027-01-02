package com.kingmang.ixion.lexer

import com.kingmang.ixion.lexer.TokenType.Companion.find
import java.io.File
import java.io.IOException
import java.io.PushbackReader
import java.io.Reader
import java.lang.String
import org.apache.commons.text.StringEscapeUtils

/** Scans Ixion source from a reader, tracking one-based line and column numbers. */
class LexerImpl(input: Reader) : Lexer {
    /** Reads the file into memory before scanning. */
    constructor(file: File) : this(file.readText().reader())

    /** Character stream with pushback for operator and comment lookahead. */
    private val reader: PushbackReader = PushbackReader(input, 5)

    /** Line containing the next character. */
    private var line: Int = 1

    /** Column of the next character. */
    private var col: Int = 1

    /** Skips whitespace and comments and returns the next token or an explicit EOF token. */
    override fun tokenize(): Token {
        skipWhitespace()

        val startLine = line
        val startCol = col
        val currentChar = peek()

        if (currentChar == '\u0000') {
            return Token(TokenType.EOF, startLine, startCol, "")
        }

        if (isAlpha(currentChar)) {
            return consumeIdentifierToken(startLine, startCol)
        }

        if (isDigit(currentChar)) {
            return consumeNumberToken(startLine, startCol)
        }

        if (currentChar == '"') {
            return consumeStringToken(startLine, startCol)
        }

        if (currentChar == '\'') {
            return consumeCharToken(startLine, startCol)
        }

        return consumeOperatorToken(startLine, startCol)
    }

    /** Returns the position of the next unread character. */
    override fun position(): Position =
        Position(this.line, this.col)

    /** Consumes whitespace and comments up to the next token. */
    private fun skipWhitespace() {
        while (true) {
            val currentChar = peek()

            when (currentChar) {
                ' ', '\r', '\t', '\n' -> advance()
                '/' -> if (!handleComment()) return
                else -> return
            }
        }
    }

    /** Consumes a comment if the slash starts one, leaving division untouched otherwise. */
    private fun handleComment(): Boolean {
        val nextChar = peekNext()

        if (nextChar == '/') {
            skipSingleLineComment()
            return true
        } else if (nextChar == '*') {
            skipMultiLineComment()
            return true
        }
        return false
    }

    /** Skips a line comment up to a newline or end of input. */
    private fun skipSingleLineComment() {
        advance()
        advance()

        while (peek() != '\n' && peek() != '\u0000') {
            advance()
        }
    }

    /** Consumes a block comment and reports its starting line if unterminated. */
    private fun skipMultiLineComment() {
        advance()
        advance()

        var nextTwoChars: kotlin.String
        do {
            val c = advance()
            if (c == '\u0000') {
                throw RuntimeException("Unterminated multi-line comment at line $line")
            }
            nextTwoChars = peek().toString() + peekNext()
        } while (nextTwoChars != "*/")

        advance()
        advance()
    }

    /** Reads a quoted character and its escape sequence if present. */
    private fun consumeCharToken(line: Int, col: Int): Token {
        advance()

        val currentChar = peek()
        val charValue: Char

        if (currentChar == '\\') {
            advance()
            val escapeChar = peek()
            charValue = when (escapeChar) {
                'n' -> '\n'
                't' -> '\t'
                'r' -> '\r'
                'b' -> '\b'
                'f' -> '\u000c'
                '\'' -> '\''
                '\\' -> '\\'
                '0' -> '\u0000'
                else -> {
                    advance()
                    '\\'
                }
            }
            advance()
        } else {
            charValue = currentChar
            advance()
        }

        if (peek() != '\'') {
            return Token(TokenType.ERROR, line, col, "Unterminated character literal")
        }

        advance()

        return Token(TokenType.CHAR, line, col, charValue.toString())
    }

    /** Consumes one character and updates the source coordinates. */
    private fun advance(): Char {
        try {
            val charCode = reader.read()
            if (charCode == -1) {
                return '\u0000'
            }

            if (charCode == '\n'.code) {
                line++
                col = 1
            } else {
                col++
            }

            return charCode.toChar()
        } catch (e: IOException) {
            e.printStackTrace()
            return '\u0000'
        }
    }

    /** Reads a name and checks whether its spelling is reserved. */
    private fun consumeIdentifierToken(line: Int, col: Int): Token {
        val word = buildString {
            do {
                append(advance())
            } while (isAlphaNumeric(peek()))
        }
        return Token(find(word) ?: TokenType.IDENTIFIER, line, col, word)
    }

    /** Reads a numeric literal and determines its token kind from its spelling. */
    private fun consumeNumberToken(line: Int, col: Int): Token {
        val sb = StringBuilder()
        fun digits() {
            while (isDigit(peek())) sb.append(advance())
        }

        digits()
        var kind = TokenType.INT
        if (peek() == '.') {
            kind = TokenType.FLOAT
            sb.append(advance())
            digits()
        }
        if (peek() == 'e' || peek() == 'E') {
            kind = TokenType.FLOAT
            sb.append(advance())
            if (peek() == '-' || peek() == '+') sb.append(advance())
            if (!isDigit(peek())) return Token(TokenType.ERROR, line, col, "Expected exponent digits")
            digits()
        }
        when (peek()) {
            'd', 'f' -> {
                val suffix = advance()
                sb.append(suffix)
                kind = if (suffix == 'd') TokenType.DOUBLE else TokenType.FLOAT
            }
        }
        return Token(kind, line, col, sb.toString())
    }

    /** Reads a quoted string and decodes escape sequences. */
    private fun consumeStringToken(line: Int, col: Int): Token {
        advance()

        val sb = StringBuilder()
        var currentChar = peek()
        while (currentChar != '"' && currentChar != '\u0000') {
            sb.append(advance())
            currentChar = peek()
        }

        advance()

        val stringLiteral = sb.toString()
        val escapedString: kotlin.String = StringEscapeUtils.unescapeJava(stringLiteral)

        return Token(TokenType.STRING, line, col, escapedString)
    }

    /** Recognizes punctuation and operators using lookahead. */
    private fun consumeOperatorToken(line: Int, col: Int): Token {
        val currentChar = peek()
        val nextChar = peekNext()
        val twoCharOperator = String.valueOf(charArrayOf(currentChar, nextChar))

        val longToken = find(twoCharOperator)
        val shortToken = find(currentChar.toString())

        if (longToken != null) {
            advance()
            advance()
            return Token(longToken, line, col, twoCharOperator)
        }

        if (shortToken != null) {
            advance()
            return Token(shortToken, line, col, currentChar.toString())
        }

        advance()
        return Token(TokenType.ERROR, line, col, currentChar.toString())
    }

    /** Checks whether a character can begin an identifier. */
    private fun isAlpha(c: Char): Boolean {
        return Character.isLetter(c) || c == '_'
    }

    /** Checks whether a character can continue an identifier. */
    private fun isAlphaNumeric(c: Char): Boolean {
        return isAlpha(c) || isDigit(c)
    }

    /** Recognizes decimal digits. */
    private fun isDigit(c: Char): Boolean {
        return c in '0'..'9'
    }

    /** Inspects the current character without consuming it. */
    private fun peek(): Char {
        try {
            val charCode = reader.read()
            if (charCode == -1) {
                return '\u0000'
            }

            reader.unread(charCode)
            return charCode.toChar()
        } catch (e: IOException) {
            e.printStackTrace()
            return '\u0000'
        }
    }

    /** Inspects the character following the current one without advancing. */
    private fun peekNext(): Char {
        try {
            val firstChar = reader.read()
            val secondChar = reader.read()

            if (secondChar == -1) {
                return '\u0000'
            }

            reader.unread(secondChar)
            reader.unread(firstChar)

            return secondChar.toChar()
        } catch (e: IOException) {
            e.printStackTrace()
            return '\u0000'
        }
    }
}
