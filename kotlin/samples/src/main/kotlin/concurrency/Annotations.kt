package concurrency

annotation class ThreadSafe
annotation class DeadlockBug
annotation class GuardedBy(val name: String)