package com.kingmang.ixion.exception

class ModuleNotFoundException : IxException(
    13,
    "Cannot resolve module `{0}`.",
    "Check the path in the use declaration."
)
