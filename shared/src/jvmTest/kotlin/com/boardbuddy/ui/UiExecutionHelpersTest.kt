package com.boardbuddy.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UiExecutionHelpersTest {

    @Test
    fun executeFormSaveSafelyReportsFailureAndRethrowsCancellation() = runTest {
        var reportedError: String? = null
        executeFormSaveSafely(
            errorPrefix = "Failed to save item",
            onError = { reportedError = it },
            block = { error("disk full") }
        )
        assertEquals("Failed to save item: disk full", reportedError)

        reportedError = null
        assertFailsWith<CancellationException> {
            executeFormSaveSafely(
                errorPrefix = "Failed to save item",
                onError = { reportedError = it },
                block = { throw CancellationException("leaving screen") }
            )
        }
        assertNull(reportedError)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun sequentialActionQueueRunsFifoAndIsolatesErrors() = runTest {
        val log = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val gate = CompletableDeferred<Unit>()

        val queue = SequentialActionQueue(
            scope = this,
            onError = { prefix, t -> errors += "$prefix: ${t.message}" }
        )

        assertTrue(
            queue.enqueue("Action 1") {
                log += "start-1"
                gate.await()
                log += "end-1"
            }
        )
        assertTrue(
            queue.enqueue("Action 2") {
                log += "start-2"
                error("boom")
            }
        )
        assertTrue(
            queue.enqueue("Action 3") {
                log += "run-3"
            }
        )

        advanceUntilIdle()
        assertEquals(listOf("start-1"), log)

        gate.complete(Unit)
        queue.close()
        advanceUntilIdle()

        assertEquals(listOf("start-1", "end-1", "start-2", "run-3"), log)
        assertEquals(listOf("Action 2: boom"), errors)
    }
}
