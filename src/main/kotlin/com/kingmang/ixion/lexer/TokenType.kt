package com.kingmang.ixion.lexer

enum class TokenType(
    val representation: String? = null,
    val isKeyword: Boolean = false
) {
    CASE("case", isKeyword = true),
    WITH("with", isKeyword = true),
    NEVER("never", isKeyword = true),
    FOR("for", isKeyword = true),
    WHILE("while", isKeyword = true),
    IF("if", isKeyword = true),
    ELSE("else", isKeyword = true),
    RETURN("return", isKeyword = true),
    STRUCT("struct", isKeyword = true),
    ENUM("enum", isKeyword = true),
    DEF("def", isKeyword = true),
    TYPEALIAS("type", isKeyword = true),
    LET("let", isKeyword = true),
    MUT("mut", isKeyword = true),
    PUB("pub", isKeyword = true),
    USE("use", isKeyword = true),
    NEW("new", isKeyword = true),
    LAMBDA("lambda", isKeyword = true),

    LPAREN("("),
    RPAREN(")"),
    LBRACE("{"),
    RBRACE("}"),
    LBRACK("["),
    RBRACK("]"),
    COMMA(","),
    VARARGS("..."),
    RANGE(".."),
    DOT("."),
    MODULE("::"),
    COLON(":"),
    DEFAULT("_"),

    ASSIGN("="),
    GE(">="),
    LE("<="),
    GT(">"),
    LT("<"),
    EQUAL("=="),
    NOTEQUAL("!="),
    AND("&&"),
    OR("||"),
    XOR("^"),
    ADD("+"),
    MUL("*"),
    SUB("-"),
    DIV("/"),
    MOD("%"),
    POW("**"),
    PIPE("|"),
    ARROW("=>"),

    ASSIGNADD("+="),
    ASSIGNSUB("-="),
    ASSIGNMUL("*="),
    ASSIGNDIV("/="),
    ASSIGNMOD("%="),
    ASSIGNXOR("^="),

    NOT("!"),
    PLUSPLUS("++"),
    MINUSMINUS("--"),

    TRUE("true", isKeyword = true),
    FALSE("false", isKeyword = true),
    STRING,
    IDENTIFIER,
    INT,
    FLOAT,
    DOUBLE,
    CHAR,
    NUMBER,

    ERROR,
    EOF;

    companion object {
        private val matcher = entries.mapNotNull { token ->
            token.representation?.let { it to token }
        }.toMap()

        fun find(representation: String?): TokenType? = matcher[representation]

        fun isKeyword(str: String?): Boolean = find(str)?.isKeyword == true
    }
}
