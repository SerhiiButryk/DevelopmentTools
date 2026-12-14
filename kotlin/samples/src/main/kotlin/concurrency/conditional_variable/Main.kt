package concurrency.conditional_variable

import concurrency.GuardedBy
import concurrency.ThreadSafe
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock
import kotlin.random.Random

/**
 * Condition locks.
 *
 * Demonstrates a thread-safe bounded queue using ReentrantLock conditions.
 *
 * Operations:
 *      - put(data): caller waits if the buffer is full.
 *      - getHeadAndRemove(): caller waits if the buffer is empty.
 *
 */

@ThreadSafe
class Queue(size: Int) {

    private val lock = ReentrantLock()

    private val signalBufferIsEmpty = lock.newCondition()
    private val signalBufferIsFull = lock.newCondition()

    @GuardedBy("lock")
    private val buffer = Array(size) { 0 }
    @GuardedBy("lock")
    private var lastElementPointer: Int = 0

    val size
        get() = lastElementPointer

    fun put(data: Int) {
        lock.withLock {
            println("put() size = ${buffer.size}, elems = $lastElementPointer IN")

            while (lastElementPointer == buffer.size) {
                // Need to wait
                println("put() full, waiting...")
                signalBufferIsFull.await()
            }

            println("put() proceed")

            buffer[lastElementPointer++] = data

            signalBufferIsEmpty.signal()

            println("put() size = ${buffer.size}, elems = $lastElementPointer OUT")
        }
    }

    fun getHeadAndRemove(): Int {
        lock.withLock {

            println("getHeadAndRemove() size = ${buffer.size}, elems = $lastElementPointer IN")

            while (lastElementPointer == 0) {
                // Need to wait
                println("getHeadAndRemove() no elements, waiting...")
                signalBufferIsEmpty.await()
            }

            println("getHeadAndRemove() proceed")

            val first = buffer[0]

            lastElementPointer -= 1

            signalBufferIsFull.signal()

            println("getHeadAndRemove() size = ${buffer.size}, elems = $lastElementPointer OUT")

            return first
        }

    }

}

fun main() {
}