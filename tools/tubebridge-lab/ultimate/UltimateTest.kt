import com.liskovsoft.smartyoutubetv2.common.utils.TubeRequestEpoch
import com.liskovsoft.smartyoutubetv2.common.utils.TubeStartupTasks
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

fun main() {
    var assertions = 0
    fun verify(ok: Boolean) { check(ok) { "case $assertions" }; assertions++ }
    val epoch = TubeRequestEpoch()
    repeat(100_000) {
        val token = epoch.token()
        verify(epoch.current(token))
        epoch.invalidate()
        verify(!epoch.current(token))
    }
    val threads = (1..4).map { Thread { repeat(50_000) { epoch.invalidate() } } }
    val before = epoch.token()
    threads.forEach { it.start() }; threads.forEach { it.join() }
    verify(epoch.token() - before == 200_000L)
    val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    try {
        runBlocking {
            val fired = AtomicInteger()
            val finished = CountDownLatch(1)
            val distinct = CountDownLatch(1)
            val canceled = AtomicInteger()
            val task = Runnable { fired.incrementAndGet(); finished.countDown() }
            val other = Runnable { distinct.countDown() }
            val registry = TubeStartupTasks(dispatcher)
            withContext(dispatcher) {
                repeat(1000) { registry.schedule(task, 20) }
                registry.schedule(other, 20)
                verify(fired.get() == 0)
            }
            verify(finished.await(5, TimeUnit.SECONDS))
            verify(distinct.await(5, TimeUnit.SECONDS))
            withContext(dispatcher) {
                delay(50)
                verify(fired.get() == 1)
                registry.schedule(task, 0)
                registry.schedule(Runnable { canceled.incrementAndGet() }, 30_000)
            }
            withContext(dispatcher) {
                delay(50)
                verify(fired.get() == 2)
                registry.close()
                registry.schedule(Runnable { canceled.incrementAndGet() }, 0)
                delay(20)
                verify(canceled.get() == 0)
            }
            println("PASS: 1000 identical pending startup requests -> 1 execution; distinct task runs; reschedule and close verified")
        }
    } finally { dispatcher.close() }
    println("PASS: $assertions assertions (200000 epoch checks plus concurrency/lifecycle checks)")
}
