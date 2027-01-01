package com.kingmang.ixion.exception

class VoidUsageException : IxException(
    23,
    "This JVM method returns no value.",
    "Call the method as a statement."
)
