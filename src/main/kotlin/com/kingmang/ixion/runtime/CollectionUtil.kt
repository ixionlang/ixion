package com.kingmang.ixion.runtime

import java.util.Collections
import javax.annotation.Nonnull

/** Provides the binary name used by generated code for the nested list wrapper. */
// Generated programs refer to the nested class by its binary name.
class CollectionUtil private constructor() {
    /** Copies incoming storage and never exposes a mutable collection or iterator. */
    class IxListWrapper(elements: Collection<*>, val name: String) : Iterable<Any?> {
        /** Read-only snapshot of the supplied elements. */
        private val storage: List<Any?> = Collections.unmodifiableList(ArrayList(elements))

        /** Creates an empty list carrying the supplied element type tag. */
        constructor(name: String) : this(emptyList<Any?>(), name)

        /** Returns the number of elements in the snapshot. */
        fun size(): Int = storage.size

        /** Reads the element at a zero-based index. */
        fun element(index: Int): Any? = storage[index]

        /** Copies the suffix starting at [index] and retains the element type tag. */
        fun tail(index: Int): IxListWrapper = IxListWrapper(storage.drop(index), name)

        /** Iterates over the snapshot without exposing a removal operation. */
        @Nonnull
        override fun iterator(): Iterator<Any?> = storage.iterator()

        /** Formats the list snapshot in iteration order. */
        override fun toString(): String = storage.toString()
    }
}
