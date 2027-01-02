package com.kingmang.ixion.exception

/** Reports a call for which no overload accepts the supplied argument types. */
class FunctionSignatureMismatchException : IxException(
    6,
    "No overload of `{0}` accepts ({1}).",
    "Compare the argument order and types with the declared signatures."
)
