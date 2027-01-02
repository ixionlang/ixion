package com.kingmang.ixion.exception

/** Reports a field absent from the receiver type. */
class FieldNotPresentException : IxException(
    5,
    "Type `{1}` has no field named `{0}`.",
    null
)