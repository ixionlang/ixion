package com.kingmang.ixion.exception

class RedeclarationException : IxException(
    18,
    "The name `{0}` is already bound in this scope.",
    "Choose a distinct name for the new declaration."
)
