package com.kingmang.ixion.modules

import com.kingmang.ixion.exception.Panic
import com.kingmang.ixion.runtime.AdtValue
import com.kingmang.ixion.runtime.CollectionUtil.IxListWrapper
import com.kingmang.ixion.runtime.PreludeValues
import com.kingmang.ixion.runtime.ixfunction.IxFunction1
import com.kingmang.ixion.runtime.ixfunction.IxFunction2
import java.util.*
import java.util.stream.IntStream

/** Native implementations of standard input, output, iteration and immutable list operations. */
//std
@Suppress("unused")
object Prelude {

    /** Reports a panic and terminates execution. */
    @JvmStatic
    fun panic(msg: Any?) {
        Panic(msg as String?).send()
    }

    /** Prints a value followed by a line break. */
    @JvmStatic
    fun println(arg: Any) {
        kotlin.io.println(arg.toString())
    }

    /** Prints a value without a trailing line break. */
    @JvmStatic
    fun print(arg: Any) {
        kotlin.io.print(arg.toString())
    }

    /** Reads one line or returns null at end of input. */
    @JvmStatic
    fun readLine(): String? = readlnOrNull()

    /** Iterates from [start] inclusive to [stop] exclusive. */
    @JvmStatic
    fun <T> range(start: Int, stop: Int): MutableIterator<Int?> {
        return IntStream.range(start, stop).boxed().iterator()
    }

    /** Rejects legacy mutation and directs callers to [append]. */
    // Retained only to provide migration diagnostics; these methods cannot mutate data.
    @JvmStatic
    fun push(values: IxListWrapper, value: Any?): Nothing =
        error("list.immutable: use std::append")

    /** Rejects legacy removal and directs callers to list patterns. */
    @JvmStatic
    fun pop(values: IxListWrapper): Nothing =
        error("list.immutable: use pattern matching")

    /** Returns a new list with [value] after the original elements. */
    @JvmStatic
    fun append(values: IxListWrapper, value: Any?): IxListWrapper =
        IxListWrapper(values.toList() + value, values.name)

    /** Returns both lists in order, preserving the left list's element tag. */
    @JvmStatic
    fun concat(left: IxListWrapper, right: IxListWrapper): IxListWrapper =
        IxListWrapper(left.toList() + right.toList(), left.name)

    /** Returns Some for an in-bounds index and None otherwise. */
    @JvmStatic
    fun get(values: IxListWrapper, index: Int): AdtValue =
        if (index >= 0 && index < values.size()) PreludeValues.some(values.name, values.element(index))
        else PreludeValues.none(values.name)

    /** Returns an optional copy with one element replaced, leaving [values] unchanged. */
    @JvmStatic
    fun updated(values: IxListWrapper, index: Int, value: Any?): AdtValue {
        if (index < 0 || index >= values.size()) {
            return PreludeValues.none(values.name + "[]")
        }
        val result = values.toMutableList()
        result[index] = value
        return PreludeValues.some(values.name + "[]", IxListWrapper(result, values.name))
    }

    /** Transforms elements in order and labels the result with the supplied output type tag. */
    @JvmStatic
    fun map(values: IxListWrapper, transform: IxFunction1<Any?, Any?>, types: Array<String>): IxListWrapper {
        val result = ArrayList<Any?>(values.size())
        for (value in values) {
            result.add(transform.apply(value))
        }
        return IxListWrapper(result, types[1])
    }

    /** Retains elements accepted by [predicate] in their original order. */
    @JvmStatic
    fun filter(values: IxListWrapper, predicate: IxFunction1<Any?, Boolean>): IxListWrapper {
        val result = ArrayList<Any?>()
        for (value in values) {
            if (predicate.apply(value) == true) {
                result.add(value)
            }
        }
        return IxListWrapper(result, values.name)
    }

    /** Applies [transform] from left to right starting with [initial]. */
    @JvmStatic
    fun fold(values: IxListWrapper, initial: Any?, transform: IxFunction2<Any?, Any?, Any?>): Any? {
        var accumulator = initial
        for (value in values) {
            accumulator = transform.apply(accumulator, value)
        }
        return accumulator
    }

    /** Returns the list size or the number of UTF-16 code units in a string. */
    @JvmStatic
    fun len(r: Any?): Int {
        return when (r) {
            is IxListWrapper -> r.size()
            is String -> r.length
            else -> error("len expects an immutable list or a string")
        }
    }
}
