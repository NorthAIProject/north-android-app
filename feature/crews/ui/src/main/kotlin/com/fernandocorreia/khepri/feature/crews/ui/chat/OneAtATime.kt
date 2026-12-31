package com.fernandocorreia.khepri.feature.crews.ui.chat

/** Runs one at a time; however many are asked for meanwhile, one more follows. Called from one thread. */
internal class OneAtATime {
    private var isRunning = false
    private var again = false

    suspend fun run(work: suspend () -> Unit) {
        if (isRunning) {
            again = true
            return
        }
        isRunning = true
        try {
            do {
                again = false
                work()
            } while (again)
        } finally {
            isRunning = false
        }
    }
}
