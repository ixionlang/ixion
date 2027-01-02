package com.kingmang.ixion.exception

/** Reports a postfix update on an operand that is not a mutable number. */
class CannotPostfixException : IxException(
    3,
    "Postfix `{0}` requires a mutable number, found `{1}`.",
    null
)
