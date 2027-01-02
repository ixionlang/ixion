package com.kingmang.ixion.exception

/** Reports a return path incompatible with the declared result. */
class ReturnTypeMismatchException : IxException(
    20,
    "Function `{0}` expects `{1}`, but this path returns `{2}`.",
    "Check each return and any path that reaches the end of the body."
)
