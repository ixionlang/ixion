package com.kingmang.ixion.exception

/** Reports an argument incompatible with its formal parameter. */
class ParameterTypeMismatchException : IxException(
    16,
    "Expected an argument of type `{1}`, received `{0}`.",
    null
)
