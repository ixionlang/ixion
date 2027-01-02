package com.kingmang.ixion.exception

/** Reports a void JVM call used where a value is required. */
class VoidUsageException : IxException(
    23,
    "This JVM method returns no value.",
    "Call the method as a statement."
)
