package com.kingmang.ixion.exception

/** Reports a name already bound in the relevant scope. */
class RedeclarationException : IxException(
    18,
    "The name `{0}` is already bound in this scope.",
    "Choose a distinct name for the new declaration."
)
