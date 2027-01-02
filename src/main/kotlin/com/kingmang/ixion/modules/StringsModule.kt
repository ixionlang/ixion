
package com.kingmang.ixion.modules

/** Native text operations for the Ixion strings module. */
@Suppress("unused")
object StringModule {

    /** Splits on a nonempty literal delimiter and preserves empty segments. */
    @JvmStatic
    fun split(s: String, delimiter: String): com.kingmang.ixion.runtime.CollectionUtil.IxListWrapper {
        require(delimiter.isNotEmpty()) {
            "split delimiter must not be empty"
        }
        return com.kingmang.ixion.runtime.CollectionUtil.IxListWrapper(
            s.split(delimiter), "string"
        )
    }

    /** Checks for an exact prefix at the start of the string. */
    @JvmStatic
    fun startsWith(s: String, prefix: String): Boolean = s.startsWith(prefix)

    /** Returns the substring from [start] inclusive to [end] exclusive. */
    @JvmStatic
    fun substring(s: String, start: Int, end: Int): String = s.substring(start, end)

    /** Converts the string to uppercase. */
    @JvmStatic
    fun toUpperCase(s: String): String = s.uppercase()

    /** Converts the string to lowercase. */
    @JvmStatic
    fun toLowerCase(s: String): String = s.lowercase()

    /** Capitalizes space-delimited words while preserving spaces. */
    @JvmStatic
    fun toTitleCase(s: String): String {
        val words = s.split(" ")
        val sb = StringBuilder()
        for ((i, word) in words.withIndex()) {
            if (i > 0) {
                sb.append(" ")
            }
            if (word.isNotEmpty()) {
                sb.append(word[0].uppercaseChar())
                if (word.length > 1) {
                    sb.append(word.substring(1).lowercase())
                }
            }
        }
        return sb.toString()
    }

    /** Compares strings using case-sensitive equality. */
    @JvmStatic
    fun equals(a: String, b: String): Boolean = a == b
}
