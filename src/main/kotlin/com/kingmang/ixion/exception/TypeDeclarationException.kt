package com.kingmang.ixion.exception

/** Reports an invalid type definition or dependency. */
class TypeDeclarationException : IxException(
    40,
    "Invalid type declaration: {0}.",
    "Check the type name, alias dependencies and type parameters."
)
