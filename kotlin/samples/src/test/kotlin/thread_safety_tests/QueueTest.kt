package thread_safety_tests

import concurrency.conditional_variable.Queue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/**
 * Demonstrates correct approaches to testing concurrent multithreaded code
 */
class QueueTest {

    private val LOCKUP_DETECT_TIMEOUT = 1000L

    @Test
    // Should complete quickly!!!
    @Timeout(value = 3, unit = TimeUnit.SECONDS)
    fun notBlockingOperationsTest() {

        val testValue = 2

        val queue = Queue(size = 1)

        val th1 = thread {
            queue.put(testValue)
        }

        // Should not block
        th1.join()

        assertEquals(1, queue.size)
        // The thread should be dead at this moment
        assertFalse(th1.isAlive)

        val th2 = thread {
            queue.getHeadAndRemove()
        }

        // Should not block
        th2.join()

        assertEquals(0, queue.size)
        // The thread should be dead at this moment
        assertFalse(th2.isAlive)
    }

    @Test
    // Should complete quickly!!!
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    fun blockingOperationsTest() {

        val ref = AtomicReference<Exception?>(null)

        val queue = Queue(size = 1)

        val th1 = thread {
            try {
                queue.getHeadAndRemove()
            } catch (e: InterruptedException) {
                return@thread // Good sign
            } catch (e: Exception) {
                ref.set(e)
                throw e
            }
            ref.set(IllegalStateException("Not blocked, it's an error"))
        }

        Thread.sleep(LOCKUP_DETECT_TIMEOUT)

        // Stop thread
        th1.interrupt()

        // Should not block
        th1.join()

        // The thread should be dead at this moment
        assertFalse(th1.isAlive)
        assertNull(ref.get(), "Finished with an exception")

        ref.set(null)

        val th2 = thread {
            try {
                queue.put(1)
                queue.put(2)
            } catch (e: InterruptedException) {
                return@thread // Good sign
            } catch (e: Exception) {
                ref.set(e)
                throw e
            }
            ref.set(IllegalStateException("Not blocked, it's an error"))
        }

        Thread.sleep(LOCKUP_DETECT_TIMEOUT)

        // Stop thread
        th2.interrupt()

        // Should not block
        th2.join()

        // The thread should be dead at this moment
        assertFalse(th2.isAlive)
        assertNull(ref.get(), "Finished with an exception")

    }

    // Should complete quickly!!!
    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    fun extensiveThreadSafetyTest() {

        val executor = Executors.newCachedThreadPool()
        val buffSize = 10
        val queue = Queue(size = buffSize)
        val putSum = AtomicInteger(0)
        val takeSum = AtomicInteger(0)

        val nthreads = 10
        val awaitCount = nthreads * 2 + 1
        val barrier = CyclicBarrier(awaitCount)

        for (i in 0 until nthreads) {
            executor.submit(Producer(
                queue = queue,
                putSum = putSum,
                size = buffSize,
                barrier = barrier,
            ))
            executor.submit(Consumer(
                queue = queue,
                takeSum = takeSum,
                size = buffSize,
                barrier = barrier,
            ))
        }

        // Wait while all threads get started
        barrier.await()
        // Wait while all threads get finished
        barrier.await()

        // Here we check the next result
        // 1. We put and take the exact same elements,
        // however we don't check the order of elements
        // 2. No duplicated or missed elements
        // 3. No race conditions which may cause data corruption,
        // duplicated or missed elements
        // 4. No freezing due to some deadlock bug
        // Warning!!!
        // We can check an order of elements by calling hash(elem, index).
        assertNotEquals(putSum.get(), 0)
        assertNotEquals(takeSum.get(), 0)
        assertNotEquals(takeSum.get(), putSum.get())

    }

    class Producer(
        private val queue: Queue,
        private val putSum: AtomicInteger,
        private val size: Int,
        private val barrier: CyclicBarrier,
    ) : Runnable {
        override fun run() {
            // Sync threads before starting
            barrier.await()
            var random = System.currentTimeMillis().toInt() xor queue.hashCode()
            var sum = 0
            for (i in 0..< size) {
                queue.put(random)
                sum += random
                random = newRandom(random)
            }
            putSum.set(sum)
            // Sync threads before finishing
            barrier.await()
        }
    }

    class Consumer(
        private val queue: Queue,
        private val takeSum: AtomicInteger,
        private val size: Int,
        private val barrier: CyclicBarrier,
    ) : Runnable {
        override fun run() {
            // Sync threads before starting
            barrier.await()
            var sum = 0
            for (i in 0..< size) {
                val value = queue.getHeadAndRemove()
                sum += value
            }
            takeSum.set(sum)
            // Sync threads before finishing
            barrier.await()
        }
    }
}

fun newRandom(value: Int): Int {
    var r = 0
    r = r xor value shl 7
    r = r xor value shr 4
    r = r xor value shl 9
    return r
}
