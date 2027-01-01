package com.kingmang.ixion.exception

class FunctionSignatureMismatchException : IxException(
    6,
    "No overload of `{0}` accepts ({1}).",
    "Compare the argument order and types with the declared signatures."
)
