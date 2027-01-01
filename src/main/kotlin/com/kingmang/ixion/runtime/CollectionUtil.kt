package com.kingmang.ixion.runtime

import java.util.Collections
import javax.annotation.Nonnull

// Generated programs refer to the nested class by its binary name.
class CollectionUtil private constructor() {
    /** Copies incoming storage and never exposes a mutable collection or iterator. */
    class IxListWrapper(elements: Collection<*>, val name: String) : Iterable<Any?> {
        private val storage: List<Any?> = Collections.unmodifiableList(ArrayList(elements))

        constructor(name: String) : this(emptyList<Any?>(), name)

        fun size(): Int = storage.size
        fun element(index: Int): Any? = storage[index]
        fun tail(index: Int): IxListWrapper = IxListWrapper(storage.drop(index), name)

        @Nonnull
        override fun iterator(): Iterator<Any?> = storage.iterator()

        override fun toString(): String = storage.toString()
    }
}
