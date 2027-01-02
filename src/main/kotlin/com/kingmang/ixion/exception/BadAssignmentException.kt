package com.kingmang.ixion.exception

/** Reports a mismatch between a binding and its assigned value. */
class BadAssignmentException : IxException(
    1,
    "Binding `{0}` expects `{1}`, but the assigned value has type `{2}`.",
    "Check the annotation and the expression on the right."
)
