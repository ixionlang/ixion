package com.kingmang.ixion.exception

class CannotPostfixException : IxException(
    3,
    "Postfix `{0}` requires a mutable number, found `{1}`.",
    null
)
