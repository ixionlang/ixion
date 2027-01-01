package com.kingmang.ixion.exception

class ListTypeException : IxException(
    10,
    "List element has type `{0}`, expected `{1}`.",
    "Use a common element type for the list."
)
