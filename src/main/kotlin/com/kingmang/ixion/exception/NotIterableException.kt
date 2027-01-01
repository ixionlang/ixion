package com.kingmang.ixion.exception

class NotIterableException : IxException(
    15,
    "A for loop cannot iterate over `{0}`.",
    "Use a list, a string or a range."
)
