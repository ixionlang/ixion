package com.kingmang.ixion.exception

import com.kingmang.ixion.api.IxApi.Companion.exit

/** Reports a fatal error raised by an Ixion program. */
class Panic(private val message: String?) {
    companion object {
        /** ANSI prefix for panic messages. */
        private const val R = "\u001B[31m"

        /** Restores the terminal color. */
        private const val RESET = "\u001B[0m"
    }

    /** Reports the panic and requests exit status one. */
    fun send() {
        exit(R + ("panic: $message") + RESET, 1)
    }
}
