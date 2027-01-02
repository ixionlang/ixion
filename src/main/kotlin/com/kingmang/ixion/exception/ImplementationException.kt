package com.kingmang.ixion.exception

/** Reports an internal compiler failure with guidance for a bug report. */
class ImplementationException : IxException(
    8,
    "Ixion compiler error. {0}",
    "Please include the source expression and compiler version in a bug report."
)
