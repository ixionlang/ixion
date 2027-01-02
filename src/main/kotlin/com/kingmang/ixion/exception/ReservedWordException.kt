package com.kingmang.ixion.exception

/** Reports a keyword used as a declaration name. */
class ReservedWordException : IxException(
    19,
    "The keyword `{0}` cannot be used as a name.",
    null
)