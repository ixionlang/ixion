package com.kingmang.ixion.runtime

/** JVM bridge for native functions returning values declared in stdlib/prelude.ix. */
internal object PreludeValues {
    /** Constructs a present optional value with its element tag. */
    fun some(type: String, value: Any?) = AdtValue("<prelude>::Option[$type]", "Some", arrayOf(value))

    /** Constructs an absent optional value while retaining its element tag. */
    fun none(type: String) = AdtValue("<prelude>::Option[$type]", "None", emptyArray())

    /** Wraps a successful payload in a tagged Result. */
    // The JSON and HTTP APIs both report errors as strings.
    fun ok(type: String, value: Any?) = AdtValue("<prelude>::Result[$type,string]", "Ok", arrayOf(value))

    /** Wraps an error payload in a tagged Result. */
    fun err(type: String, message: String) = AdtValue("<prelude>::Result[$type,string]", "Err", arrayOf(message))
}
