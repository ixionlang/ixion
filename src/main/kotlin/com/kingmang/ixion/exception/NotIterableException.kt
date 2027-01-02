package com.kingmang.ixion.exception

/** Reports a loop source that does not support iteration. */
class NotIterableException : IxException(
    15,
    "A for loop cannot iterate over `{0}`.",
    "Use a list, a string or a range."
)
