package com.kingmang.ixion.exception

/** Reports code that cannot be reached by control flow. */
class UnreachableException : IxException(
    22,
    "Unreachable code detected.",
    null
)