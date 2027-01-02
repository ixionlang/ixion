package com.kingmang.ixion.parser

import com.kingmang.ixion.lexer.Position

/** Common source location contract for syntax tree nodes. */
interface Node {
    /** Location used for diagnostics, if available. */
    val position: Position?
}