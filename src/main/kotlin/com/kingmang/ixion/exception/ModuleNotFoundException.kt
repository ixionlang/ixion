package com.kingmang.ixion.exception

/** Reports an import whose module cannot be resolved. */
class ModuleNotFoundException : IxException(
    13,
    "Cannot resolve module `{0}`.",
    "Check the path in the use declaration."
)
