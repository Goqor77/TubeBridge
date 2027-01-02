package com.liskovsoft.smartyoutubetv2.common.utils

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart

/** Main-thread-confined task registry. Duplicate startup requests share one pending job.
 * Keeps original delays; does not move media-service/UI work onto an I/O dispatcher.
 * close() is terminal; the owning presenter is discarded after close().
 */
class TubeStartupTasks @JvmOverloads constructor(dispatcher: CoroutineDispatcher = Dispatchers.Main) {
    private val root = SupervisorJob()
    private val scope = CoroutineScope(root + dispatcher)
    private val pending = HashMap<Runnable, Job>()
    fun schedule(task: Runnable, delayMs: Long) {
        require(delayMs >= 0)
        if (!root.isActive || pending.containsKey(task)) return
        // Register before starting, even when the dispatcher executes inline.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try { if (delayMs > 0) delay(delayMs) }
            finally { pending.remove(task) }
            task.run()
        }
        pending[task] = job
        job.start()
    }
    fun close() { root.cancel(); pending.clear() }
}
