package com.kingmang.ixion.modules

import com.kingmang.ixion.runtime.ixfunction.IxFunction0
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Runs Ixion callbacks on JVM threads identified by integer handles. */
@Suppress("unused")
object AsyncModule {
    /** Assigns a distinct handle to each submitted task. */
    private val nextTaskId = AtomicInteger(1)

    /** Threads currently registered for waiting or interruption. */
    private val tasks = ConcurrentHashMap<Int, Thread>()

    /** Starts [task] on a new thread and returns its handle. Completion removes the handle even on failure. */
    @JvmStatic
    fun run(task: IxFunction0<Any?>): Int {
        val taskId = nextTaskId.getAndIncrement()
        val thread = Thread {
            try {
                task.apply()
            } finally {
                tasks.remove(taskId)
            }
        }

        thread.name = "ixion-async-$taskId"
        tasks[taskId] = thread
        thread.start()
        return taskId
    }

    /** Waits [delayMs] milliseconds on a worker thread before invoking [task]. */
    @JvmStatic
    fun runDelayed(delayMs: Int, task: IxFunction0<Any?>): Int {
        require(delayMs >= 0) {
            "delay must be >= 0"
        }
        return run(
            IxFunction0 {
                Thread.sleep(delayMs.toLong())
                task.apply()
            }
        )
    }

    /** Returns false for unknown or completed handles. */
    @JvmStatic
    fun isRunning(taskId: Int): Boolean {
        val thread = tasks[taskId] ?: return false
        return thread.isAlive
    }

    /** Waits for the registered thread to finish, returning immediately for an unknown handle. */
    @JvmStatic
    fun await(taskId: Int) {
        tasks[taskId]?.join()
    }

    /** Requests interruption and returns whether the handle was registered. */
    @JvmStatic
    fun cancel(taskId: Int): Boolean {
        val thread = tasks[taskId] ?: return false
        thread.interrupt()
        return true
    }

    /** Suspends the calling thread for a nonnegative number of milliseconds. */
    @JvmStatic
    fun sleep(ms: Int) {
        require(ms >= 0) {
            "sleep ms must be >= 0"
        }
        Thread.sleep(ms.toLong())
    }
}
