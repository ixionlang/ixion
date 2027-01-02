package com.kingmang.ixion.exception

/** Reports a list element incompatible with the expected element type. */
class ListTypeException : IxException(
    10,
    "List element has type `{0}`, expected `{1}`.",
    "Use a common element type for the list."
)
