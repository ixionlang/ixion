package com.kingmang.ixion.exception

/** Reports a property lookup that failed on the indicated type. */
class PropertyNotFoundException : IxException(
    17,
    "Type `{0}` contains no field `{1}`.",
    null
)