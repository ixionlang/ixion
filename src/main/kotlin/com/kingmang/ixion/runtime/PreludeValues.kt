package com.kingmang.ixion.runtime

/** JVM bridge for native functions returning values declared in stdlib/prelude.ix. */
internal object PreludeValues {
    fun some(type: String, value: Any?) = AdtValue("<prelude>::Option[$type]", "Some", arrayOf(value))
    fun none(type: String) = AdtValue("<prelude>::Option[$type]", "None", emptyArray())

    // The JSON and HTTP APIs both report errors as strings.
    fun ok(type: String, value: Any?) = AdtValue("<prelude>::Result[$type,string]", "Ok", arrayOf(value))
    fun err(type: String, message: String) = AdtValue("<prelude>::Result[$type,string]", "Err", arrayOf(message))
}
