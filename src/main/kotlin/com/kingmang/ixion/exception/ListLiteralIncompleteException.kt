package com.kingmang.ixion.exception

/** Reports an empty list whose element type cannot be inferred. */
class ListLiteralIncompleteException : IxException(
    9,
    "The empty list has no inferred element type.",
    "Provide a list annotation, for example `let xs: int[] = []`."
)
