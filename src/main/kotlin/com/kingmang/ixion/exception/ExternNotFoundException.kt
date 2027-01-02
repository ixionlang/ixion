package com.kingmang.ixion.exception

/** Reports a JVM type missing from the compiler classpath. */
class ExternNotFoundException : IxException(
    4,
    "Cannot load JVM type `{0}`.",
    "Check the qualified class name and the compiler classpath."
)
