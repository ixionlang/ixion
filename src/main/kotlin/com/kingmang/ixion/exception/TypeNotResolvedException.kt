package com.kingmang.ixion.exception

class TypeNotResolvedException : IxException(
    21,
    "Cannot infer the type of `{0}`.",
    "Give the binding an explicit type."
)
