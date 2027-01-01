package com.kingmang.ixion.exception

class ListLiteralIncompleteException : IxException(
    9,
    "The empty list has no inferred element type.",
    "Provide a list annotation, for example `let xs: int[] = []`."
)
