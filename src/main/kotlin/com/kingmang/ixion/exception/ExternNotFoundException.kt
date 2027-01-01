package com.kingmang.ixion.exception

class ExternNotFoundException : IxException(
    4,
    "Cannot load JVM type `{0}`.",
    "Check the qualified class name and the compiler classpath."
)
