package com.kingmang.ixion.exception

/** Reports a method missing from the target type. */
class MethodNotFoundException : IxException(
    12,
    "Method `{0}` not found.",
    null
)