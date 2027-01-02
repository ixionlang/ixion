package com.kingmang.ixion.api

/** Controls optional compiler tracing. */
object Debugger {
    /** Enables diagnostic output to standard output. */
    var DEBUG: Boolean = false

    /** ANSI prefix for trace messages. */
    private const val BLUE_START = "\u001B[34m"

    /** Restores the terminal color after a trace. */
    private const val RESET = "\u001B[0m"

    /** Prints [message] in blue when tracing is enabled. */
    @JvmStatic
    fun debug(message: String) {
        if (DEBUG) {
            println(BLUE_START + message + RESET)
        }
    }
}
