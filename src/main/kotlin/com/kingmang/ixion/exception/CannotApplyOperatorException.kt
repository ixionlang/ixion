package com.kingmang.ixion.exception

/** Reports an operator unsupported by the two operand types. */
class CannotApplyOperatorException : IxException(
    2,
    "Operator `{0}` does not support operands `{1}` and `{2}`.",
    null
)
