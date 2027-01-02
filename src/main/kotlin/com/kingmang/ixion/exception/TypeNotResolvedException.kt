package com.kingmang.ixion.exception

/** Reports a binding whose type cannot be inferred. */
class TypeNotResolvedException : IxException(
    21,
    "Cannot infer the type of `{0}`.",
    "Give the binding an explicit type."
)
