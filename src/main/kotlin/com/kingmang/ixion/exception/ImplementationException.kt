package com.kingmang.ixion.exception

class ImplementationException : IxException(
    8,
    "Ixion compiler error. {0}",
    "Please include the source expression and compiler version in a bug report."
)
