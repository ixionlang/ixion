package com.kingmang.ixion.exception

/** Reports an attempt to reassign an immutable binding. */
class MutabilityException : IxException(
    14,
    "Binding `{0}` is immutable and cannot be reassigned.",
    "Declare a local binding with `let mut` to allow reassignment."
)