package com.kingmang.ixion.exception

/** Reports a name with no visible binding. */
class IdentifierNotFoundException : IxException(
    7,
    "No binding named `{0}` is visible here.",
    "Check the local scope and the module qualifier."
)
