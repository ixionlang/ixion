package com.kingmang.ixion.exception

class FieldNotPresentException : IxException(
    5,
    "Type `{1}` has no field named `{0}`.",
    null
)