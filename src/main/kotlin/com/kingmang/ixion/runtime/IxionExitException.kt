package com.kingmang.ixion.runtime

/** Carries an exit status across the boundary between the compiler and its caller. */
class IxionExitException : RuntimeException {
    /** Status to report to the invoking process. */
    val code: Int

    /** Associates an exit status with a diagnostic message. */
    constructor(message: String?, code: Int) : super(message) {
        this.code = code
    }

    /** Preserves the underlying failure together with its exit status. */
    constructor(cause: Throwable?, code: Int) : super(cause) {
        this.code = code
    }
}